package io.temporal.samples.bookingsaga;

import io.temporal.client.WorkflowClient;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Where a test runs its workflows. By default, Temporal's in-process test server with time
 * skipping. With -Dtemporal.address=host:port, a real Temporal server: then every test gets its own
 * task queue, and time is real.
 */
final class TemporalTestEnv implements AutoCloseable {

  static final String ADDRESS = System.getProperty("temporal.address", "").trim();

  static boolean realServer() {
    return !ADDRESS.isEmpty();
  }

  private final TestWorkflowEnvironment testEnv;
  private final WorkflowServiceStubs service;
  private final WorkerFactory factory;
  private final WorkflowClient client;
  private final String taskQueue;

  TemporalTestEnv(String baseTaskQueue) {
    if (realServer()) {
      testEnv = null;
      service =
          WorkflowServiceStubs.newServiceStubs(
              WorkflowServiceStubsOptions.newBuilder().setTarget(ADDRESS).build());
      client = WorkflowClient.newInstance(service);
      factory = WorkerFactory.newInstance(client);
      taskQueue = baseTaskQueue + "-" + UUID.randomUUID();
    } else {
      testEnv = TestWorkflowEnvironment.newInstance();
      service = null;
      client = testEnv.getWorkflowClient();
      factory = null;
      taskQueue = baseTaskQueue;
    }
  }

  /** The task queue for this test: the sample's own, or a unique one on a real server. */
  String taskQueue() {
    return taskQueue;
  }

  /** A workflow ID: the given one, or a unique one on a real server. */
  String workflowId(String base) {
    return realServer() ? base + "-" + UUID.randomUUID() : base;
  }

  Worker newWorker() {
    return realServer() ? factory.newWorker(taskQueue) : testEnv.newWorker(taskQueue);
  }

  void start() {
    if (realServer()) {
      factory.start();
    } else {
      testEnv.start();
    }
  }

  WorkflowClient client() {
    return client;
  }

  /** Lets time pass: skipped on the test server, waited for on a real server. */
  void sleep(Duration duration) throws InterruptedException {
    if (realServer()) {
      Thread.sleep(duration.toMillis());
    } else {
      testEnv.sleep(duration);
    }
  }

  @Override
  public void close() throws InterruptedException {
    if (realServer()) {
      factory.shutdownNow();
      factory.awaitTermination(10, TimeUnit.SECONDS);
      service.shutdownNow();
      service.awaitTermination(10, TimeUnit.SECONDS);
    } else {
      testEnv.close();
    }
  }
}
