# HelloSaga: Temporal to Dapr

Source: `temporal/src/main/java/io/temporal/samples/hello/HelloSaga.java`.
Port: `src/main/java/io/diagrid/samples/hello/HelloSaga.java`.

## How each construct maps

| Temporal | Dapr port | Concept-map row |
| --- | --- | --- |
| `SagaWorkflow` / `SagaWorkflowImpl` | `SagaWorkflowImpl implements Workflow`, registered as `SagaWorkflow` | T01 |
| `ChildWorkflowOperation`, `ChildWorkflowCompensation` | Two `Workflow` classes, called with `ctx.callChildWorkflow(name, amount, null, null, Void.class)` | T01, T17 |
| `ActivityOperation` with `execute` and `compensate` | Two activities, `ExecuteActivity` and `CompensateActivity`, registered as `Execute` and `Compensate` | T02 |
| `Workflow.newActivityStub(...)` and typed calls | `ctx.callActivity(name, amount, ACTIVITY_RETRY, Void.class)` | T03 |
| Default activity retry (no `RetryOptions`) | `ACTIVITY_RETRY`: 1 s, x2.0, max 100 s, `Integer.MAX_VALUE` attempts, 1 h retry timeout | T04 |
| `setStartToCloseTimeout(2s)` and `(10s)` | Dropped; see C09 below | T06 |
| `Async.procedure(activity::execute, 20)` then `result.get()` | `Task<Void> result = ctx.callActivity(...)`, then `result.await()` | T03 |
| `Saga` with `setParallelCompensation(false)` | A `Deque<Runnable>` used as a stack, each entry awaiting its call | T21 |
| `saga.addCompensation(() -> System.out.println(...))` | A stack entry that logs through `ctx.getLogger()` | T21, T27 |
| `throw new RuntimeException("some error")` in `try`, `catch (Exception e)` | `throw new SomeError("some error")`, `catch (TaskFailedException \| SomeError e)` | T21 |
| Task queue `HelloSagaTaskQueue` | App ID `hello-saga` | T28 |

Child workflows get no retry policy: Temporal does not retry a child workflow unless
`ChildWorkflowOptions` sets one, and this sample does not.

## Checklist

| Line | Result |
| --- | --- |
| C01 | Pass. The catch names `TaskFailedException` and the sample's own `SomeError`, neither of which `OrchestratorBlockedException` extends. |
| C02 | Pass. No `finally`. |
| C03 | **Accepted.** The compensation for `execute(20)` is registered before its result is known, as in the original, so it runs even if `execute(20)` finally fails. Kept because the eval input does this on purpose. |
| C04 | Pass. Every compensation awaits its call. |
| C05 | Pass. Every activity call has `ACTIVITY_RETRY`. Child workflows have none, matching Temporal's default. |
| C06 | Pass. `setMaxNumberOfAttempts(Integer.MAX_VALUE)`. |
| C07 | Pass. `setRetryTimeout(1h)`. **Open decision:** Temporal retried without limit; 1 hour is this port's choice. |
| C08 | Not applicable: no non-retryable failures. |
| C09 | **Accepted.** The start-to-close timeouts are dropped and the activities have no deadline of their own. The activities only print, so there is nothing to bound. |
| C10, C14, C16, C17 | Not applicable. |
| C11, C12 | Pass. |
| C13 | Pass. The original's `System.out` compensation now uses `ctx.getLogger()`. |
| C15 | Not applicable: no event waits. |
| C18 | Pass. The workflow takes no input and returns nothing, as before. Registered names are internal. |
| C19 | Not applicable: the activities write nothing external. |
| C20 | Not applicable to a sample. A real cut-over drains running Temporal workflows first. |
| C21 | Pass. `HelloSagaIT` checks the activity order and the result on a real sidecar. |
