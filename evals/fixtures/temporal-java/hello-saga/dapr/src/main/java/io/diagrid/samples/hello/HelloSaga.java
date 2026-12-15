/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/hello/HelloSaga.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.hello;

import io.dapr.durabletask.Task;
import io.dapr.durabletask.TaskFailedException;
import io.dapr.workflows.Workflow;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import io.dapr.workflows.WorkflowContext;
import io.dapr.workflows.WorkflowStub;
import io.dapr.workflows.WorkflowTaskOptions;
import io.dapr.workflows.WorkflowTaskRetryPolicy;
import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.client.WorkflowState;
import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Dapr port of Temporal's HelloSaga: run a child workflow and an activity, then throw on purpose
 * and undo the completed work in reverse order.
 *
 * <p>Temporal's {@code Saga} helper has no Dapr equivalent, so the compensations are an explicit
 * stack. The catch names {@link TaskFailedException} and the sample's own error, never {@code
 * Exception}: Dapr's {@code await()} suspends the workflow by throwing, and a broad catch would
 * run the compensations while nothing has failed.
 */
public class HelloSaga {

  // Temporal task queue "HelloSagaTaskQueue" becomes the Dapr app ID.
  static final String APP_ID = "hello-saga";

  static final String WORKFLOW_ID = "HelloSagaTaskWorkflow";

  // Registered names. Temporal's default activity type is the method name, capitalized.
  public static final String EXECUTE = "Execute";
  public static final String COMPENSATE = "Compensate";
  public static final String CHILD_OPERATION = "ChildWorkflowOperation";
  public static final String CHILD_COMPENSATION = "ChildWorkflowCompensation";
  public static final String SAGA_WORKFLOW = "SagaWorkflow";

  /**
   * Temporal retries every activity by default (1 s, x2.0, max 100 s, unlimited attempts). A Dapr
   * activity without a policy runs once, so every call carries this policy. "Unlimited" becomes a
   * large attempt count bounded by a retry timeout.
   */
  static final WorkflowTaskOptions ACTIVITY_RETRY =
      new WorkflowTaskOptions(
          WorkflowTaskRetryPolicy.newBuilder()
              .setFirstRetryInterval(Duration.ofSeconds(1))
              .setBackoffCoefficient(2.0)
              .setMaxRetryInterval(Duration.ofSeconds(100))
              .setMaxNumberOfAttempts(Integer.MAX_VALUE)
              .setRetryTimeout(Duration.ofHours(1))
              .build());

  /** Temporal's {@code ActivityOperation.execute}. */
  public static class ExecuteActivity implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      int amount = ctx.getInput(Integer.class);
      System.out.println("ActivityOperationImpl.execute() is called with amount " + amount);
      return null;
    }
  }

  /** Temporal's {@code ActivityOperation.compensate}. */
  public static class CompensateActivity implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      int amount = ctx.getInput(Integer.class);
      System.out.println("ActivityCompensationImpl.compensate() is called with amount " + amount);
      return null;
    }
  }

  /** Temporal's {@code ChildWorkflowOperation}: one activity call. */
  public static class ChildWorkflowOperationImpl implements Workflow {
    @Override
    public WorkflowStub create() {
      return ctx -> {
        int amount = ctx.getInput(Integer.class);
        ctx.callActivity(EXECUTE, amount, ACTIVITY_RETRY, Void.class).await();
        ctx.complete(null);
      };
    }
  }

  /** Temporal's {@code ChildWorkflowCompensation}: one activity call. */
  public static class ChildWorkflowCompensationImpl implements Workflow {
    @Override
    public WorkflowStub create() {
      return ctx -> {
        int amount = ctx.getInput(Integer.class);
        ctx.callActivity(COMPENSATE, amount, ACTIVITY_RETRY, Void.class).await();
        ctx.complete(null);
      };
    }
  }

  /** The error the sample throws on purpose to trigger compensation. */
  static final class SomeError extends RuntimeException {
    SomeError(String message) {
      super(message);
    }
  }

  /** Temporal's {@code SagaWorkflowImpl}. */
  public static class SagaWorkflowImpl implements Workflow {
    @Override
    public WorkflowStub create() {
      return ctx -> {
        // Replaces Saga with setParallelCompensation(false): run last-in first, one at a time.
        Deque<Runnable> compensations = new ArrayDeque<>();
        try {
          // Child workflow, then register its compensation child workflow. Temporal does not
          // retry child workflows by default, so the child call has no retry policy either.
          ctx.callChildWorkflow(CHILD_OPERATION, 10, null, null, Void.class).await();
          compensations.push(
              () -> ctx.callChildWorkflow(CHILD_COMPENSATION, -10, null, null, Void.class).await());

          // Async activity: start it, register its compensation, then wait for the result.
          // As in the original, the compensation is registered before the result is known.
          Task<Void> result = ctx.callActivity(EXECUTE, 20, ACTIVITY_RETRY, Void.class);
          compensations.push(
              () -> ctx.callActivity(COMPENSATE, -20, ACTIVITY_RETRY, Void.class).await());
          result.await();

          // A compensation that is plain workflow code, not an activity or child workflow.
          compensations.push(
              () -> ctx.getLogger().info("Other compensation logic in main workflow."));

          // Throw on purpose to show compensation on an exception.
          throw new SomeError("some error");

        } catch (TaskFailedException | SomeError e) {
          // We catch our exception and trigger workflow compensation.
          while (!compensations.isEmpty()) {
            compensations.pop().run();
          }
        }
        ctx.complete(null);
      };
    }
  }

  /** Starts the runtime, runs one instance and prints its status. */
  public static void main(String[] args) throws Exception {
    WorkflowRuntime runtime =
        new WorkflowRuntimeBuilder()
            .registerWorkflow(SAGA_WORKFLOW, SagaWorkflowImpl.class)
            .registerWorkflow(CHILD_OPERATION, ChildWorkflowOperationImpl.class)
            .registerWorkflow(CHILD_COMPENSATION, ChildWorkflowCompensationImpl.class)
            .registerActivity(EXECUTE, ExecuteActivity.class)
            .registerActivity(COMPENSATE, CompensateActivity.class)
            .build();
    runtime.start(false);

    try (DaprWorkflowClient client = new DaprWorkflowClient()) {
      String id = client.scheduleNewWorkflow(SAGA_WORKFLOW, null, WORKFLOW_ID);
      WorkflowState state = client.waitForWorkflowCompletion(id, Duration.ofMinutes(1), true);
      System.out.println("Workflow " + id + " finished: " + state.getRuntimeStatus());
    } finally {
      runtime.close();
    }
    System.exit(0);
  }
}
