package io.diagrid.samples.bookingsaga;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.dapr.durabletask.TaskFailedException;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.client.WorkflowRuntimeStatus;
import io.dapr.workflows.client.WorkflowState;
import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingFailureException;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The port on a real sidecar. The expected sequences are the same as in the Temporal project's
 * TripBookingParityTest; keep the two in step.
 *
 * <p>The original bookFlight always fails, so the happy path needs a test activity whose flight
 * booking succeeds. The failure path uses the original behaviour: a non-retryable failure.
 */
class TripBookingIT {

  /** Records every activity invocation, including failed attempts, in order. */
  static final List<String> CALLS = Collections.synchronizedList(new ArrayList<>());

  static final Map<String, String> REQUEST_IDS = new ConcurrentHashMap<>();
  static final Map<String, AtomicInteger> ATTEMPTS = new ConcurrentHashMap<>();
  static final Map<String, Integer> FAIL_FIRST = new ConcurrentHashMap<>();
  static volatile boolean flightFailsLikeUpstream = false;

  /** One recording activity, registered under each of the six names. */
  static final class Recording implements WorkflowActivity {
    private final String method;

    Recording(String method) {
      this.method = method;
    }

    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      CALLS.add(method);
      REQUEST_IDS.put(method, r.requestId());
      int attempt = ATTEMPTS.computeIfAbsent(method, k -> new AtomicInteger()).incrementAndGet();
      if (attempt <= FAIL_FIRST.getOrDefault(method, 0)) {
        throw new IllegalStateException("injected failure of " + method + ", attempt " + attempt);
      }
      if (method.equals("bookFlight") && flightFailsLikeUpstream) {
        throw new BookingFailureException("Flight booking did not work");
      }
      return method + "-" + r.name();
    }
  }

  private static DaprTestSidecar sidecar;
  private static WorkflowRuntime runtime;
  private static DaprWorkflowClient client;

  @BeforeAll
  static void startSidecar() throws Exception {
    sidecar = new DaprTestSidecar(TripBookingClient.APP_ID);
    runtime =
        new WorkflowRuntimeBuilder(sidecar.properties())
            .registerWorkflow(TripBookingWorkflowImpl.NAME, TripBookingWorkflowImpl.class)
            .registerActivity(TripBookingActivities.RESERVE_CAR, new Recording("reserveCar"))
            .registerActivity(TripBookingActivities.BOOK_HOTEL, new Recording("bookHotel"))
            .registerActivity(TripBookingActivities.BOOK_FLIGHT, new Recording("bookFlight"))
            .registerActivity(TripBookingActivities.CANCEL_CAR, new Recording("cancelCar"))
            .registerActivity(TripBookingActivities.CANCEL_HOTEL, new Recording("cancelHotel"))
            .registerActivity(TripBookingActivities.CANCEL_FLIGHT, new Recording("cancelFlight"))
            .build();
    runtime.start(false);
    client = new DaprWorkflowClient(sidecar.properties());
  }

  @AfterAll
  static void stopSidecar() throws Exception {
    if (client != null) {
      client.close();
    }
    if (runtime != null) {
      runtime.close();
    }
    if (sidecar != null) {
      sidecar.close();
    }
  }

  @BeforeEach
  void reset() {
    CALLS.clear();
    REQUEST_IDS.clear();
    ATTEMPTS.clear();
    FAIL_FIRST.clear();
    flightFailsLikeUpstream = false;
  }

  private WorkflowState bookTrip(String name) throws Exception {
    String id = client.scheduleNewWorkflow(TripBookingWorkflowImpl.NAME, name);
    return client.waitForWorkflowCompletion(id, Duration.ofSeconds(60), true);
  }

  @Test
  void happyPath_booksCarHotelFlightInOrder() throws Exception {
    WorkflowState state = bookTrip("trip1");

    assertEquals(WorkflowRuntimeStatus.COMPLETED, state.getRuntimeStatus());
    assertEquals(List.of("reserveCar", "bookHotel", "bookFlight"), CALLS);
    Booking booking = state.readOutputAs(Booking.class);
    assertEquals("reserveCar-trip1", booking.getCarReservationID());
    assertEquals("bookHotel-trip1", booking.getHotelReservationID());
    assertEquals("bookFlight-trip1", booking.getFlightReservationID());
  }

  @Test
  void flakyStep_failsTwiceThenIsRetriedByThePolicy() throws Exception {
    FAIL_FIRST.put("reserveCar", 2);

    WorkflowState state = bookTrip("trip1");

    assertEquals(WorkflowRuntimeStatus.COMPLETED, state.getRuntimeStatus());
    assertEquals(
        List.of(
            "reserveCar", // attempt 1 fails
            "reserveCar", // attempt 2 fails
            "reserveCar", // attempt 3 succeeds
            "bookHotel",
            "bookFlight"),
        CALLS);
    assertEquals("reserveCar-trip1", state.readOutputAs(Booking.class).getCarReservationID());
  }

  @Test
  void failurePath_nonRetryableFlightFailure_noRetryThenAllThreeCompensated() throws Exception {
    flightFailsLikeUpstream = true;

    WorkflowState state = bookTrip("trip1");

    assertEquals(WorkflowRuntimeStatus.FAILED, state.getRuntimeStatus());
    // The workflow rethrows the TaskFailedException of the flight activity.
    assertEquals(TaskFailedException.class.getName(), state.getFailureDetails().getErrorType());
    assertTrue(
        state.getFailureDetails().getErrorMessage().endsWith("Flight booking did not work"),
        state.getFailureDetails().getErrorMessage());

    // Forward steps in order; bookFlight runs exactly once because the retry handler stops it.
    assertEquals(List.of("reserveCar", "bookHotel", "bookFlight"), CALLS.subList(0, 3));
    // Compensation runs in parallel, as setParallelCompensation(true) did, so only the set is
    // fixed. The flight is cancelled too: its compensation is registered before the call.
    assertEquals(
        Set.of("cancelCar", "cancelHotel", "cancelFlight"),
        Set.copyOf(CALLS.subList(3, CALLS.size())));
    assertEquals(6, CALLS.size());
    // Each cancel gets the request ID of the step it undoes.
    assertEquals(REQUEST_IDS.get("reserveCar"), REQUEST_IDS.get("cancelCar"));
    assertEquals(REQUEST_IDS.get("bookHotel"), REQUEST_IDS.get("cancelHotel"));
    assertEquals(REQUEST_IDS.get("bookFlight"), REQUEST_IDS.get("cancelFlight"));
  }
}
