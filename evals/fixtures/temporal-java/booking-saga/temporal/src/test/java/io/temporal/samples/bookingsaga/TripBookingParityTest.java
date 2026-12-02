package io.temporal.samples.bookingsaga;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.temporal.client.WorkflowException;
import io.temporal.client.WorkflowOptions;
import io.temporal.failure.ApplicationFailure;
import io.temporal.worker.Worker;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Behaviour of the original sample on Temporal's in-process test server. The Dapr port's
 * TripBookingIT asserts the same sequences, so keep the expected lists identical on both sides.
 *
 * <p>Runs on the in-process test server by default, or on a real server with
 * -Dtemporal.address=host:port (see {@link TemporalTestEnv}).
 *
 * <p>The upstream bookFlight always fails, so the happy path needs a test activity whose flight
 * booking succeeds. The failure path uses the upstream behaviour: a non-retryable failure.
 */
public class TripBookingParityTest {

  /** Records every activity invocation, including failed attempts, in order. */
  static class RecordingActivities implements TripBookingActivities {
    final List<String> calls = Collections.synchronizedList(new ArrayList<>());
    final Map<String, String> requestIds = new ConcurrentHashMap<>();
    final Map<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
    final Map<String, Integer> failFirst = new ConcurrentHashMap<>();
    volatile boolean flightFailsLikeUpstream = false;
    final long start = System.currentTimeMillis();

    private String record(String method, String requestId, String name) {
      calls.add(method);
      System.out.println("TIMELINE " + method + " +" + (System.currentTimeMillis() - start) + "ms");
      requestIds.put(method, requestId);
      int attempt = attempts.computeIfAbsent(method, k -> new AtomicInteger()).incrementAndGet();
      if (attempt <= failFirst.getOrDefault(method, 0)) {
        throw new IllegalStateException("injected failure of " + method + ", attempt " + attempt);
      }
      return method + "-" + name;
    }

    @Override
    public String reserveCar(String requestId, String name) {
      return record("reserveCar", requestId, name);
    }

    @Override
    public String bookFlight(String requestId, String name) {
      String id = record("bookFlight", requestId, name);
      if (flightFailsLikeUpstream) {
        throw ApplicationFailure.newNonRetryableFailure(
            "Flight booking did not work", "bookingFailure");
      }
      return id;
    }

    @Override
    public String bookHotel(String requestId, String name) {
      return record("bookHotel", requestId, name);
    }

    @Override
    public String cancelFlight(String requestId, String name) {
      return record("cancelFlight", requestId, name);
    }

    @Override
    public String cancelHotel(String requestId, String name) {
      return record("cancelHotel", requestId, name);
    }

    @Override
    public String cancelCar(String requestId, String name) {
      return record("cancelCar", requestId, name);
    }
  }

  private TemporalTestEnv env;
  private RecordingActivities activities;
  private TripBookingWorkflow workflow;

  @BeforeEach
  void setUp() {
    env = new TemporalTestEnv(TripBookingClient.TASK_QUEUE);
    Worker worker = env.newWorker();
    worker.registerWorkflowImplementationTypes(TripBookingWorkflowImpl.class);
    activities = new RecordingActivities();
    worker.registerActivitiesImplementations(activities);
    env.start();
    workflow =
        env.client()
            .newWorkflowStub(
                TripBookingWorkflow.class,
                WorkflowOptions.newBuilder().setTaskQueue(env.taskQueue()).build());
  }

  @AfterEach
  void tearDown() throws InterruptedException {
    env.close();
  }

  @Test
  void happyPath_booksCarHotelFlightInOrder() {
    Booking booking = workflow.bookTrip("trip1");

    assertEquals(List.of("reserveCar", "bookHotel", "bookFlight"), activities.calls);
    assertEquals("reserveCar-trip1", booking.getCarReservationID());
    assertEquals("bookHotel-trip1", booking.getHotelReservationID());
    assertEquals("bookFlight-trip1", booking.getFlightReservationID());
  }

  @Test
  void flakyStep_failsTwiceThenIsRetriedByDefault() {
    activities.failFirst.put("reserveCar", 2);

    Booking booking = workflow.bookTrip("trip1");

    assertEquals(
        List.of(
            "reserveCar", // attempt 1 fails
            "reserveCar", // attempt 2 fails
            "reserveCar", // attempt 3 succeeds
            "bookHotel",
            "bookFlight"),
        activities.calls);
    assertEquals("reserveCar-trip1", booking.getCarReservationID());
  }

  @Test
  void failurePath_nonRetryableFlightFailure_noRetryThenAllThreeCompensated() {
    activities.flightFailsLikeUpstream = true;

    WorkflowException e = assertThrows(WorkflowException.class, () -> workflow.bookTrip("trip1"));
    ApplicationFailure cause = assertInstanceOf(ApplicationFailure.class, e.getCause().getCause());
    assertEquals("Flight booking did not work", cause.getOriginalMessage());

    // Forward steps in order; bookFlight runs exactly once because its failure is non-retryable.
    assertEquals(List.of("reserveCar", "bookHotel", "bookFlight"), activities.calls.subList(0, 3));
    // Compensation runs in parallel (setParallelCompensation(true)), so only the set is fixed.
    // The flight is cancelled too: its compensation is registered before the call.
    assertEquals(
        Set.of("cancelCar", "cancelHotel", "cancelFlight"),
        Set.copyOf(activities.calls.subList(3, activities.calls.size())));
    assertEquals(6, activities.calls.size());
    // Each cancel gets the request ID of the step it undoes.
    assertEquals(activities.requestIds.get("reserveCar"), activities.requestIds.get("cancelCar"));
    assertEquals(activities.requestIds.get("bookHotel"), activities.requestIds.get("cancelHotel"));
    assertEquals(activities.requestIds.get("bookFlight"), activities.requestIds.get("cancelFlight"));
  }
}
