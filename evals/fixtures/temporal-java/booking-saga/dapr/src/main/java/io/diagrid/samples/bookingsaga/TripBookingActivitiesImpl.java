/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/bookingsaga/TripBookingActivitiesImpl.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.bookingsaga;

import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingFailureException;
import io.diagrid.samples.bookingsaga.TripBookingActivities.BookingRequest;
import java.util.UUID;

/** One Dapr activity per method of the original {@code TripBookingActivitiesImpl}. */
public final class TripBookingActivitiesImpl {

  private TripBookingActivitiesImpl() {}

  public static class ReserveCar implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "reserving car for request '" + r.requestId() + "` and name `" + r.name() + "'");
      return UUID.randomUUID().toString();
    }
  }

  public static class BookFlight implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "failing to book flight for request '" + r.requestId() + "' and name '" + r.name() + "'");
      throw new BookingFailureException("Flight booking did not work");
    }
  }

  public static class BookHotel implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "booking hotel for request '" + r.requestId() + "` and name `" + r.name() + "'");
      return UUID.randomUUID().toString();
    }
  }

  public static class CancelFlight implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "cancelling flight reservation '" + r.requestId() + "' for '" + r.name() + "'");
      return UUID.randomUUID().toString();
    }
  }

  public static class CancelHotel implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "cancelling hotel reservation '" + r.requestId() + "' for '" + r.name() + "'");
      return UUID.randomUUID().toString();
    }
  }

  public static class CancelCar implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      BookingRequest r = ctx.getInput(BookingRequest.class);
      System.out.println(
          "cancelling car reservation '" + r.requestId() + "' for '" + r.name() + "'");
      return UUID.randomUUID().toString();
    }
  }
}
