package io.diagrid.samples.hello;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.client.WorkflowRuntimeStatus;
import io.dapr.workflows.client.WorkflowState;
import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The port on a real sidecar. The expected outcomes are the same as in the Temporal project's
 * HelloAwaitTest; keep the two in step.
 *
 * <p>The sample has no activity, so there is no injected activity failure here. The third case is
 * a signal that arrives late but inside the 10 second window. Unlike Temporal's test server there
 * is no time skipping, so the timeout case takes 10 real seconds.
 */
class HelloAwaitIT {

  private static DaprTestSidecar sidecar;
  private static WorkflowRuntime runtime;
  private static DaprWorkflowClient client;

  @BeforeAll
  static void startSidecar() throws Exception {
    sidecar = new DaprTestSidecar(HelloAwait.APP_ID);
    runtime =
        new WorkflowRuntimeBuilder(sidecar.properties())
            .registerWorkflow(HelloAwait.GREETING_WORKFLOW, HelloAwait.GreetingWorkflowImpl.class)
            .build();
    runtime.start(false);
    client = new DaprWorkflowClient(sidecar.properties());
  }

  @AfterAll
  static void stopSidecar() throws Exception {
    if (client != null) {
      client.close();
    }
    if (runtime != null) {
      runtime.close();
    }
    if (sidecar != null) {
      sidecar.close();
    }
  }

  private String start() {
    return client.scheduleNewWorkflow(HelloAwait.GREETING_WORKFLOW);
  }

  private WorkflowState result(String id) throws Exception {
    return client.waitForWorkflowCompletion(id, Duration.ofSeconds(60), true);
  }

  @Test
  void happyPath_signalRightAfterStart_greets() throws Exception {
    String id = start();
    client.raiseEvent(id, HelloAwait.WAIT_FOR_NAME, "World");

    WorkflowState state = result(id);
    assertEquals(WorkflowRuntimeStatus.COMPLETED, state.getRuntimeStatus());
    assertEquals("Hello World!", state.readOutputAs(String.class));
  }

  @Test
  void lateSignal_insideTheWindow_greets() throws Exception {
    String id = start();
    Thread.sleep(3_000);
    client.raiseEvent(id, HelloAwait.WAIT_FOR_NAME, "World");

    WorkflowState state = result(id);
    assertEquals(WorkflowRuntimeStatus.COMPLETED, state.getRuntimeStatus());
    assertEquals("Hello World!", state.readOutputAs(String.class));
  }

  @Test
  void failurePath_noSignalWithin10s_failsWithSignalTimeout() throws Exception {
    String id = start();

    WorkflowState state = result(id);
    assertEquals(WorkflowRuntimeStatus.FAILED, state.getRuntimeStatus());
    // Temporal reports the failure type "signal-timeout"; Dapr reports the exception class.
    assertEquals(
        HelloAwait.SignalTimeoutException.class.getName(),
        state.getFailureDetails().getErrorType());
    assertEquals(
        "WaitForName signal is not received within 10 seconds.",
        state.getFailureDetails().getErrorMessage());
  }
}
