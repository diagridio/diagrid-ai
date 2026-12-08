/*
 * Derived from temporalio/samples-java@fa7de09
 * core/src/main/java/io/temporal/samples/hello/HelloAwait.java (Apache-2.0).
 * Modified: ported from the Temporal Java SDK to the Dapr Java SDK. See NOTICE.
 */
package io.diagrid.samples.hello;

import io.dapr.durabletask.TaskCanceledException;
import io.dapr.workflows.Workflow;
import io.dapr.workflows.WorkflowStub;
import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;
import java.time.Duration;

/**
 * Dapr port of Temporal's HelloAwait: wait up to 10 seconds for a name, then greet it.
 *
 * <p>Temporal's {@code @SignalMethod waitForName} plus {@code Workflow.await(timeout, condition)}
 * becomes one external-event wait with the same timeout. The event keeps the signal's name, so a
 * client sends it the way it sent the signal. An event raised before the workflow reaches the wait
 * is buffered, as a Temporal signal is.
 */
public class HelloAwait {

  // Temporal task queue "HelloAwaitTaskQueue" becomes the Dapr app ID.
  static final String APP_ID = "hello-await";

  static final String WORKFLOW_ID = "HelloAwaitWorkflow";

  public static final String GREETING_WORKFLOW = "GreetingWorkflow";

  /** The signal name in the original: Temporal names a signal after its method. */
  public static final String WAIT_FOR_NAME = "waitForName";

  /**
   * Replaces {@code ApplicationFailure.newFailure(message, "signal-timeout")}. Dapr records the
   * failure type as this class's name, not as "signal-timeout"; the message is unchanged.
   */
  public static final class SignalTimeoutException extends RuntimeException {
    public SignalTimeoutException(String message) {
      super(message);
    }
  }

  /** Temporal's {@code GreetingWorkflowImpl}. */
  public static class GreetingWorkflowImpl implements Workflow {
    @Override
    public WorkflowStub create() {
      return ctx -> {
        String name;
        try {
          name = ctx.waitForExternalEvent(WAIT_FOR_NAME, Duration.ofSeconds(10), String.class).await();
        } catch (TaskCanceledException e) {
          // The wait timed out. Fail the workflow, as the original does.
          throw new SignalTimeoutException("WaitForName signal is not received within 10 seconds.");
        }
        ctx.complete("Hello " + name + "!");
      };
    }
  }

  /** Starts the runtime, starts the workflow, sends the name and prints the greeting. */
  public static void main(String[] args) throws Exception {
    WorkflowRuntime runtime =
        new WorkflowRuntimeBuilder()
            .registerWorkflow(GREETING_WORKFLOW, GreetingWorkflowImpl.class)
            .build();
    runtime.start(false);

    try (DaprWorkflowClient client = new DaprWorkflowClient()) {
      String id = client.scheduleNewWorkflow(GREETING_WORKFLOW, null, WORKFLOW_ID);
      // Send the waitForName event, the counterpart of the signal.
      client.raiseEvent(id, WAIT_FOR_NAME, "World");
      String greeting =
          client.waitForWorkflowCompletion(id, Duration.ofMinutes(1), true).readOutputAs(String.class);
      System.out.println(greeting);
    } finally {
      runtime.close();
    }
    System.exit(0);
  }
}
