/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/bookingsaga/TripBookingWorkflowImpl.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.bookingsaga;

import static io.diagrid.samples.bookingsaga.TripBookingActivities.BOOK_FLIGHT;
import static io.diagrid.samples.bookingsaga.TripBookingActivities.BOOK_HOTEL;
import static io.diagrid.samples.bookingsaga.TripBookingActivities.CANCEL_CAR;
import static io.diagrid.samples.bookingsaga.TripBookingActivities.CANCEL_FLIGHT;
import static io.diagrid.samples.bookingsaga.TripBookingActivities.CANCEL_HOTEL;
import static io.diagrid.samples.bookingsaga.TripBookingActivities.RESERVE_CAR;

import io.dapr.durabletask.Task;
import io.dapr.durabletask.TaskFailedException;
import io.dapr.workflows.Workflow;
import io.dapr.workflows.WorkflowStub;
import io.dapr.workflows.WorkflowTaskOptions;
import io.dapr.workflows.WorkflowTaskRetryHandler;
import io.dapr.workflows.WorkflowTaskRetryPolicy;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingFailureException;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Dapr port of Temporal's {@code TripBookingWorkflowImpl}: reserve a car, book a hotel, book a
 * flight, and cancel all three if any step fails.
 *
 * <p>Temporal's {@code Saga} helper has no Dapr equivalent, so the compensations are an explicit
 * list, started together and awaited together, which is what {@code setParallelCompensation(true)}
 * did. The catch names {@link TaskFailedException}, the counterpart of {@code ActivityFailure}.
 */
public class TripBookingWorkflowImpl implements Workflow {

  public static final String NAME = "TripBookingWorkflow";

  /**
   * Temporal retries every activity by default (1 s, x2.0, max 100 s, unlimited attempts). A Dapr
   * activity without a policy runs once, so every call carries this policy. "Unlimited" becomes a
   * large attempt count bounded by a retry timeout.
   */
  static final WorkflowTaskRetryPolicy RETRY_POLICY =
      WorkflowTaskRetryPolicy.newBuilder()
          .setFirstRetryInterval(Duration.ofSeconds(1))
          .setBackoffCoefficient(2.0)
          .setMaxRetryInterval(Duration.ofSeconds(100))
          .setMaxNumberOfAttempts(Integer.MAX_VALUE)
          .setRetryTimeout(Duration.ofHours(1))
          .build();

  /**
   * The original's bookFlight throws a non-retryable failure. Here the activity throws {@link
   * BookingFailureException} and this handler stops retrying on it. It runs again on every replay,
   * so it only reads the failure.
   */
  static final WorkflowTaskRetryHandler NON_RETRYABLE =
      retry ->
          !BookingFailureException.class.getName().equals(retry.getLastFailure().getErrorType());

  static final WorkflowTaskOptions OPTIONS = new WorkflowTaskOptions(RETRY_POLICY, NON_RETRYABLE);

  @Override
  public WorkflowStub create() {
    return ctx -> {
      String name = ctx.getInput(String.class);
      List<Supplier<Task<String>>> compensations = new ArrayList<>();
      try {
        // addCompensation is added before the actual call to handle situations when the call failed
        // due to a timeout and its success is not clear.
        // The compensation code must handle situations when the actual function wasn't executed
        // gracefully.
        BookingRequest car = new BookingRequest(ctx.newUuid().toString(), name);
        compensations.add(() -> ctx.callActivity(CANCEL_CAR, car, OPTIONS, String.class));
        String carReservationID = ctx.callActivity(RESERVE_CAR, car, OPTIONS, String.class).await();

        BookingRequest hotel = new BookingRequest(ctx.newUuid().toString(), name);
        compensations.add(() -> ctx.callActivity(CANCEL_HOTEL, hotel, OPTIONS, String.class));
        String hotelReservationId = ctx.callActivity(BOOK_HOTEL, hotel, OPTIONS, String.class).await();

        BookingRequest flight = new BookingRequest(ctx.newUuid().toString(), name);
        compensations.add(() -> ctx.callActivity(CANCEL_FLIGHT, flight, OPTIONS, String.class));
        String flightReservationID =
            ctx.callActivity(BOOK_FLIGHT, flight, OPTIONS, String.class).await();

        ctx.complete(new Booking(carReservationID, hotelReservationId, flightReservationID));
      } catch (TaskFailedException e) {
        // Start every compensation, then wait for all of them. A Dapr workflow cannot be
        // cancelled with cleanup (terminate runs no workflow code), so there is no counterpart of
        // the original's detached cancellation scope.
        List<Task<String>> running = new ArrayList<>();
        for (Supplier<Task<String>> compensation : compensations) {
          running.add(compensation.get());
        }
        ctx.allOf(running).await();
        throw e;
      }
    };
  }
}
