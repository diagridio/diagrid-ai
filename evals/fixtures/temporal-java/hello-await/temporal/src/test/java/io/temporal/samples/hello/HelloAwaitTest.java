package io.temporal.samples.hello;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowException;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.failure.ApplicationFailure;
import io.temporal.worker.Worker;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Behaviour of the original sample on Temporal's in-process test server (time skipping). The Dapr
 * port's HelloAwaitIT asserts the same outcomes.
 *
 * <p>Runs on the in-process test server by default, or on a real server with
 * -Dtemporal.address=host:port (see {@link TemporalTestEnv}). On a real server time is not
 * skipped, so the timeout case waits the full 10 seconds.
 *
 * <p>The sample has no activity, so there is no injected activity failure here. The third case is
 * a signal that arrives late but inside the 10 second window.
 */
public class HelloAwaitTest {

  private static final String WORKFLOW_ID = "HelloAwaitTest";

  private TemporalTestEnv env;
  private WorkflowClient client;
  private String workflowId;

  @BeforeEach
  void setUp() {
    env = new TemporalTestEnv(HelloAwait.TASK_QUEUE);
    Worker worker = env.newWorker();
    worker.registerWorkflowImplementationTypes(HelloAwait.GreetingWorkflowImpl.class);
    env.start();
    client = env.client();
    workflowId = env.workflowId(WORKFLOW_ID);
  }

  @AfterEach
  void tearDown() throws InterruptedException {
    env.close();
  }

  private HelloAwait.GreetingWorkflow start() {
    HelloAwait.GreetingWorkflow workflow =
        client.newWorkflowStub(
            HelloAwait.GreetingWorkflow.class,
            WorkflowOptions.newBuilder()
                .setTaskQueue(env.taskQueue())
                .setWorkflowId(workflowId)
                .build());
    WorkflowClient.start(workflow::getGreeting);
    return workflow;
  }

  private String result() {
    WorkflowStub byId = client.newUntypedWorkflowStub(workflowId);
    return byId.getResult(String.class);
  }

  @Test
  void happyPath_signalRightAfterStart_greets() {
    HelloAwait.GreetingWorkflow workflow = start();
    workflow.waitForName("World");

    assertEquals("Hello World!", result());
  }

  @Test
  void lateSignal_insideTheWindow_greets() throws InterruptedException {
    HelloAwait.GreetingWorkflow workflow = start();
    env.sleep(Duration.ofSeconds(3));
    workflow.waitForName("World");

    assertEquals("Hello World!", result());
  }

  @Test
  void failurePath_noSignalWithin10s_failsWithSignalTimeout() {
    start();
    if (!TemporalTestEnv.realServer()) {
      // Skip past the timeout. On a real server, getting the result waits for it instead.
      try {
        env.sleep(Duration.ofSeconds(30));
      } catch (InterruptedException e) {
        throw new IllegalStateException(e);
      }
    }

    WorkflowException e = assertThrows(WorkflowException.class, this::result);
    ApplicationFailure failure = assertInstanceOf(ApplicationFailure.class, e.getCause());
    assertEquals("signal-timeout", failure.getType());
    assertEquals(
        "WaitForName signal is not received within 10 seconds.", failure.getOriginalMessage());
  }
}
