/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/bookingsaga/TripBookingWorker.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.bookingsaga;

import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;

/** Hosts the workflow and its activities. Run it beside a daprd sidecar with app ID trip-booking. */
public class TripBookingWorker {

  public static void main(String[] args) {
    WorkflowRuntime runtime = register(new WorkflowRuntimeBuilder()).build();
    System.out.println("Worker started for app ID: " + TripBookingClient.APP_ID);
    // Blocks until the process is stopped.
    runtime.start(true);
  }

  /** Registers the workflow and the real activities under their names. */
  static WorkflowRuntimeBuilder register(WorkflowRuntimeBuilder builder) {
    return builder
        .registerWorkflow(TripBookingWorkflowImpl.NAME, TripBookingWorkflowImpl.class)
        .registerActivity(TripBookingActivities.RESERVE_CAR, TripBookingActivitiesImpl.ReserveCar.class)
        .registerActivity(TripBookingActivities.BOOK_FLIGHT, TripBookingActivitiesImpl.BookFlight.class)
        .registerActivity(TripBookingActivities.BOOK_HOTEL, TripBookingActivitiesImpl.BookHotel.class)
        .registerActivity(
            TripBookingActivities.CANCEL_FLIGHT, TripBookingActivitiesImpl.CancelFlight.class)
        .registerActivity(
            TripBookingActivities.CANCEL_HOTEL, TripBookingActivitiesImpl.CancelHotel.class)
        .registerActivity(TripBookingActivities.CANCEL_CAR, TripBookingActivitiesImpl.CancelCar.class);
  }
}
