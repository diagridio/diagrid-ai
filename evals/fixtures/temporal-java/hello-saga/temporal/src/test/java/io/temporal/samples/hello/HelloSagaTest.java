package io.temporal.samples.hello;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.worker.Worker;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Behaviour of the original sample on Temporal's in-process test server. The Dapr port's
 * HelloSagaIT asserts the same sequences, so keep the expected lists identical on both sides.
 *
 * <p>Runs on the in-process test server by default, or on a real server with
 * -Dtemporal.address=host:port (see {@link TemporalTestEnv}).
 *
 * <p>The sample always takes its failure path: it throws "some error" after the two steps on
 * purpose, then compensates in reverse. So the plain run is both the happy path and the
 * compensation path. The lambda compensation ("Other compensation logic") is not an activity
 * and is not in the recorded sequence.
 */
public class HelloSagaTest {

  /** Records every activity invocation, including failed attempts, in order. */
  static class RecordingActivity implements HelloSaga.ActivityOperation {
    final List<String> calls = Collections.synchronizedList(new ArrayList<>());
    final Map<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
    final Map<String, Integer> failFirst = new ConcurrentHashMap<>();
    final long start = System.currentTimeMillis();

    private void record(String call) {
      calls.add(call);
      System.out.println("TIMELINE " + call + " +" + (System.currentTimeMillis() - start) + "ms");
      int attempt = attempts.computeIfAbsent(call, k -> new AtomicInteger()).incrementAndGet();
      if (attempt <= failFirst.getOrDefault(call, 0)) {
        throw new IllegalStateException("injected failure of " + call + ", attempt " + attempt);
      }
    }

    @Override
    public void execute(int amount) {
      record("execute(" + amount + ")");
    }

    @Override
    public void compensate(int amount) {
      record("compensate(" + amount + ")");
    }
  }

  private TemporalTestEnv env;
  private RecordingActivity activities;

  @BeforeEach
  void setUp() {
    env = new TemporalTestEnv(HelloSaga.TASK_QUEUE);
    Worker worker = env.newWorker();
    worker.registerWorkflowImplementationTypes(
        HelloSaga.SagaWorkflowImpl.class,
        HelloSaga.ChildWorkflowOperationImpl.class,
        HelloSaga.ChildWorkflowCompensationImpl.class);
    activities = new RecordingActivity();
    worker.registerActivitiesImplementations(activities);
    env.start();
  }

  @AfterEach
  void tearDown() throws InterruptedException {
    env.close();
  }

  private void runWorkflow() {
    WorkflowClient client = env.client();
    HelloSaga.SagaWorkflow workflow =
        client.newWorkflowStub(
            HelloSaga.SagaWorkflow.class,
            WorkflowOptions.newBuilder().setTaskQueue(env.taskQueue()).build());
    // The workflow returns normally: its catch block compensates and does not rethrow.
    workflow.execute();
  }

  @Test
  void happyPath_runsStepsThenCompensatesInReverse() {
    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)", // child workflow ChildWorkflowOperation
            "execute(20)", // activity in the parent
            "compensate(-20)", // compensations, last registered first
            "compensate(-10)"), // child workflow ChildWorkflowCompensation
        activities.calls);
  }

  @Test
  void flakyStep_failsTwiceThenIsRetriedByDefault() {
    activities.failFirst.put("execute(20)", 2);

    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)",
            "execute(20)", // attempt 1 fails
            "execute(20)", // attempt 2 fails
            "execute(20)", // attempt 3 succeeds
            "compensate(-20)",
            "compensate(-10)"),
        activities.calls);
  }

  @Test
  void failurePath_flakyCompensationIsRetriedAndReverseOrderHolds() {
    activities.failFirst.put("compensate(-20)", 2);

    runWorkflow();

    assertEquals(
        List.of(
            "execute(10)",
            "execute(20)",
            "compensate(-20)", // attempt 1 fails
            "compensate(-20)", // attempt 2 fails
            "compensate(-20)", // attempt 3 succeeds
            "compensate(-10)"), // only then the earlier step is undone
        activities.calls);
  }
}
