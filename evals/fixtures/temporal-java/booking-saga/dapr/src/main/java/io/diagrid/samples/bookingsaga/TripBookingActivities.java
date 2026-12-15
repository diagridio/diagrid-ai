/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/bookingsaga/TripBookingActivities.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.bookingsaga;

/**
 * The activity contract of the original {@code TripBookingActivities} interface. Dapr calls an
 * activity by name with one input, so each method becomes one activity class (see {@link
 * TripBookingActivitiesImpl}) registered under the name below, and the two parameters become one
 * {@link BookingRequest}.
 */
public final class TripBookingActivities {

  private TripBookingActivities() {}

  // Registered names. Temporal's default activity type is the method name, capitalized.
  public static final String RESERVE_CAR = "ReserveCar";
  public static final String BOOK_FLIGHT = "BookFlight";
  public static final String BOOK_HOTEL = "BookHotel";
  public static final String CANCEL_FLIGHT = "CancelFlight";
  public static final String CANCEL_HOTEL = "CancelHotel";
  public static final String CANCEL_CAR = "CancelCar";

  /**
   * The parameters every activity takes.
   *
   * @param requestId used for idempotency and compensation correlation; the cancel activity gets
   *     the same ID as the booking it undoes
   * @param name customer name
   */
  public record BookingRequest(String requestId, String name) {}

  /**
   * Replaces {@code ApplicationFailure.newNonRetryableFailure(message, "bookingFailure")}. Dapr
   * activities cannot mark a failure non-retryable themselves, so the workflow's retry handler
   * stops on this type. Dapr records the failure type as this class's name, not as
   * "bookingFailure"; the message is unchanged.
   */
  public static final class BookingFailureException extends RuntimeException {
    public BookingFailureException(String message) {
      super(message);
    }
  }
}
