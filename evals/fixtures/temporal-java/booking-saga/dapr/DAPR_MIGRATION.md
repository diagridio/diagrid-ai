# Trip booking saga: Temporal to Dapr

Source: `temporal/src/main/java/io/temporal/samples/bookingsaga/`.
Port: `src/main/java/io/diagrid/samples/bookingsaga/`.

## How each construct maps

| Temporal | Dapr port | Concept-map row |
| --- | --- | --- |
| `TripBookingWorkflow` / `TripBookingWorkflowImpl.bookTrip(String name)` | `TripBookingWorkflowImpl implements Workflow`, registered as `TripBookingWorkflow`; input `String`, output `Booking` | T01 |
| `TripBookingActivities`, six methods with `(requestId, name)` | Six activity classes in `TripBookingActivitiesImpl`, one `BookingRequest(requestId, name)` input, names in `TripBookingActivities` | T02, T03 |
| Default activity retry | `RETRY_POLICY`: 1 s, x2.0, max 100 s, `Integer.MAX_VALUE` attempts, 1 h retry timeout | T04 |
| `ApplicationFailure.newNonRetryableFailure("Flight booking did not work", "bookingFailure")` | `BookingFailureException` thrown by `BookFlight`; the retry handler `NON_RETRYABLE` stops on that type | T05 |
| `setStartToCloseTimeout(10s)` | Dropped; see C09 below | T06 |
| `Workflow.randomUUID()` | `ctx.newUuid()` | T20 |
| `Saga` with `setParallelCompensation(true)`, `addCompensation` before each call | A list of compensation calls, all started in the catch and awaited with `ctx.allOf(...).await()` | T21 |
| `catch (ActivityFailure e)` ... `throw e` | `catch (TaskFailedException e)` ... `throw e` | T05, T21 |
| `Workflow.newDetachedCancellationScope(() -> saga.compensate()).run()` | Compensations run directly. There is no cancellation with cleanup in Dapr | T22 |
| Task queue `TripBooking`, workflow ID `Booking1` | App ID `trip-booking`, instance ID `Booking1` | T28 |
| `TripBookingWorker` / `TripBookingClient` | `WorkflowRuntime` / `DaprWorkflowClient` | T01 |

## Checklist

| Line | Result |
| --- | --- |
| C01 | Pass. The catch names `TaskFailedException`. |
| C02 | Pass. No `finally`. |
| C03 | **Accepted.** Each compensation is registered before its booking call, so `CancelFlight` runs although `BookFlight` failed. The original does this on purpose ("its success is not clear"), and its own test expects all three cancellations. |
| C04 | Pass. The compensations start together, as the original's parallel compensation does, and `ctx.allOf(...).await()` waits for all of them before the workflow fails. |
| C05, C06 | Pass. Every call has `OPTIONS` with a policy and an attempt count. |
| C07 | Pass. `setRetryTimeout(1h)`. **Open decision:** Temporal retried without limit; 1 hour is this port's choice. |
| C08 | Pass. The non-retryable failure is in `NON_RETRYABLE`, which only reads the failure type. |
| C09 | **Accepted.** The start-to-close timeout is dropped and the activities have no deadline of their own. They only print and return an ID, so there is nothing to bound. A real booking client needs its own HTTP timeout. |
| C10, C14 to C17 | Not applicable. |
| C11 | Pass. `ctx.newUuid()` replaces `Workflow.randomUUID()`. The activities' `UUID.randomUUID()` is activity code. |
| C12, C13 | Pass. |
| C18 | **Accepted, needs a person.** The failure type changes from `"bookingFailure"` to the class name of `BookingFailureException`, and the workflow fails with `io.dapr.durabletask.TaskFailedException` whose message is prefixed with `Task 'BookFlight' (#n) failed with an unhandled exception: `. The message `Flight booking did not work` is kept. |
| C19 | Pass. Every call carries a request ID from `ctx.newUuid()`, the same on replay, and each cancellation gets the request ID of the booking it undoes. |
| C20 | Not applicable to a sample. |
| C21 | Pass. `TripBookingIT` checks the activity order and the result on a real sidecar. |

Not covered by the checklist: dropping the detached cancellation scope (T22). In Temporal
the compensations ran even if the workflow was cancelled. Terminating a Dapr workflow runs
no workflow code, so a terminated booking is not compensated.
