package io.diagrid.samples.hello;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import io.dapr.workflows.client.DaprWorkflowClient;
import io.dapr.workflows.client.WorkflowRuntimeStatus;
import io.dapr.workflows.client.WorkflowState;
import io.dapr.workflows.runtime.WorkflowRuntime;
import io.dapr.workflows.runtime.WorkflowRuntimeBuilder;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The port on a real sidecar. The expected sequences are the same as in the Temporal project's
 * HelloSagaTest; keep the two in step.
 *
 * <p>The sample always takes its failure path: it throws "some error" after the two steps on
 * purpose, then compensates in reverse. So the plain run is both the happy path and the
 * compensation path. The logged compensation ("Other compensation logic") is not an activity and
 * is not in the recorded sequence.
 */
class HelloSagaIT {

  /** Records every activity invocation, including failed attempts, in order. */
  static final List<String> CALLS = Collections.synchronizedList(new ArrayList<>());

  static final Map<String, AtomicInteger> ATTEMPTS = new ConcurrentHashMap<>();
  static final Map<String, Integer> FAIL_FIRST = new ConcurrentHashMap<>();

  static void record(String call) {
    CALLS.add(call);
    int attempt = ATTEMPTS.computeIfAbsent(call, k -> new AtomicInteger()).incrementAndGet();
    if (attempt <= FAIL_FIRST.getOrDefault(call, 0)) {
      throw new IllegalStateException("injected failure of " + call + ", attempt " + attempt);
    }
  }

  static class RecordingExecute implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      record("execute(" + ctx.getInput(Integer.class) + ")");
      return null;
    }
  }

  static class RecordingCompensate implements WorkflowActivity {
    @Override
    public Object run(WorkflowActivityContext ctx) {
      record("compensate(" + ctx.getInput(Integer.class) + ")");
      return null;
    }
  }

  private static DaprTestSidecar sidecar;
  private static WorkflowRuntime runtime;
  private static DaprWorkflowClient client;

  @BeforeAll
  static void startSidecar() throws Exception {
    sidecar = new DaprTestSidecar(HelloSaga.APP_ID);
    runtime =
        new WorkflowRuntimeBuilder(sidecar.properties())
            .registerWorkflow(HelloSaga.SAGA_WORKFLOW, HelloSaga.SagaWorkflowImpl.class)
            .registerWorkflow(HelloSaga.CHILD_OPERATION, HelloSaga.ChildWorkflowOperationImpl.class)
            .registerWorkflow(
                HelloSaga.CHILD_COMPENSATION, HelloSaga.ChildWorkflowCompensationImpl.class)
            .registerActivity(HelloSaga.EXECUTE, new RecordingExecute())
            .registerActivity(HelloSaga.COMPENSATE, new RecordingCompensate())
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

  @BeforeEach
  void reset() {
    CALLS.clear();
    ATTEMPTS.clear();
    FAIL_FIRST.clear();
  }

  private void runWorkflow() throws Exception {
    String id = client.scheduleNewWorkflow(HelloSaga.SAGA_WORKFLOW);
    WorkflowState state = client.waitForWorkflowCompletion(id, Duration.ofSeconds(60), true);
    // The workflow completes normally: its catch block compensates and does not rethrow.
    assertEquals(WorkflowRuntimeStatus.COMPLETED, state.getRuntimeStatus());
  }

  @Test
  void happyPath_runsStepsThenCompensatesInReverse() throws Exception {
    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)", // child workflow ChildWorkflowOperation
            "execute(20)", // activity in the parent
            "compensate(-20)", // compensations, last registered first
            "compensate(-10)"), // child workflow ChildWorkflowCompensation
        CALLS);
  }

  @Test
  void flakyStep_failsTwiceThenIsRetriedByThePolicy() throws Exception {
    FAIL_FIRST.put("execute(20)", 2);

    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)",
            "execute(20)", // attempt 1 fails
            "execute(20)", // attempt 2 fails
            "execute(20)", // attempt 3 succeeds
            "compensate(-20)",
            "compensate(-10)"),
        CALLS);
  }

  @Test
  void failurePath_flakyCompensationIsRetriedAndReverseOrderHolds() throws Exception {
    FAIL_FIRST.put("compensate(-20)", 2);

    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)",
            "execute(20)",
            "compensate(-20)", // attempt 1 fails
            "compensate(-20)", // attempt 2 fails
            "compensate(-20)", // attempt 3 succeeds
            "compensate(-10)"), // only then the earlier step is undone
        CALLS);
  }
}
