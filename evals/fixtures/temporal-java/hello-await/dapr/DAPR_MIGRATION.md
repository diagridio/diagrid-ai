# HelloAwait: Temporal to Dapr

Source: `temporal/src/main/java/io/temporal/samples/hello/HelloAwait.java`.
Port: `src/main/java/io/diagrid/samples/hello/HelloAwait.java`.

## How each construct maps

| Temporal | Dapr port | Concept-map row |
| --- | --- | --- |
| `GreetingWorkflow` / `GreetingWorkflowImpl` | `GreetingWorkflowImpl implements Workflow`, registered as `GreetingWorkflow` | T01 |
| `@SignalMethod waitForName(String)` | The external event `waitForName`, sent with `DaprWorkflowClient.raiseEvent` | T09 |
| `Workflow.await(Duration.ofSeconds(10), () -> name != null)` | `ctx.waitForExternalEvent("waitForName", Duration.ofSeconds(10), String.class).await()` | T09, T11 |
| `ok == false` after the timeout | `catch (TaskCanceledException e)` around the wait | T09 |
| `ApplicationFailure.newFailure(message, "signal-timeout")` | `throw new SignalTimeoutException(message)` | none (see C18) |
| `WorkflowClient.start(...)` then the signal | `scheduleNewWorkflow(...)` then `raiseEvent(...)`. An early event is buffered | T09, T12 |
| Task queue `HelloAwaitTaskQueue` | App ID `hello-await` | T28 |

T11 suggests a loop over events and a timer for `Workflow.await`. Here the condition is
"one signal has set the field", so a single wait with the same timeout is equivalent and
simpler.

Differences that the tests do not exercise (from reading the SDKs, not run):

- A second `waitForName` signal in Temporal overwrites `name` before the condition is
  checked. In the port the first event completes the wait.
- In Temporal a signal carrying `null` leaves `name != null` false, so the workflow keeps
  waiting. In the port a `null` payload completes the wait and greets "Hello null!".

## Checklist

| Line | Result |
| --- | --- |
| C01 | Pass. The only catch names `TaskCanceledException`. |
| C02, C03, C04 | Pass or not applicable: no `finally`, no compensation. |
| C05 to C10 | Not applicable: no activities. |
| C11 to C14 | Pass. |
| C15 | Pass. The wait has the original's 10 s timeout. |
| C16, C17 | Not applicable. |
| C18 | **Accepted, needs a person.** The failure type changes from `"signal-timeout"` to `io.diagrid.samples.hello.HelloAwait$SignalTimeoutException`. Dapr has no typed application failure: it records the exception class. The message is unchanged. The signal name `waitForName` is kept as the event name. |
| C19, C20 | Not applicable. |
| C21 | Pass. `HelloAwaitIT` checks the result and the timeout on a real sidecar. |
