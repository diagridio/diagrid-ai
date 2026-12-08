/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/bookingsaga/TripBookingClient.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.bookingsaga;

import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.client.WorkflowRuntimeStatus;
import io.dapr.workflows.client.WorkflowState;
import java.time.Duration;

/** Starts one booking and prints the result, or the failure. */
public class TripBookingClient {

  // Temporal task queue "TripBooking" becomes the Dapr app ID.
  static final String APP_ID = "trip-booking";

  public static void main(String[] args) throws Exception {
    try (DaprWorkflowClient client = new DaprWorkflowClient()) {
      String id = client.scheduleNewWorkflow(TripBookingWorkflowImpl.NAME, "trip1", "Booking1");
      WorkflowState state = client.waitForWorkflowCompletion(id, Duration.ofMinutes(5), true);
      if (state.getRuntimeStatus() == WorkflowRuntimeStatus.COMPLETED) {
        System.out.println("Booking: " + state.readOutputAs(Booking.class));
      } else {
        System.out.println(state.getRuntimeStatus() + ": " + state.getFailureDetails());
      }
    }
    System.exit(0);
  }
}
