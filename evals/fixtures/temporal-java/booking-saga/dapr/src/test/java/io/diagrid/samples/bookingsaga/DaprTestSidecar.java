package io.diagrid.samples.bookingsaga;

import io.dapr.config.Properties;
import io.dapr.testcontainers.Component;
import io.dapr.testcontainers.DaprContainer;
import io.dapr.testcontainers.DaprPlacementContainer;
import io.dapr.testcontainers.DaprSchedulerContainer;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import org.testcontainers.containers.Network;
import org.testcontainers.utility.DockerImageName;

/**
 * A scheduler, a placement service and a daprd sidecar for one test class. Workflows need no app
 * port: the worker connects to the sidecar over gRPC.
 *
 * <p>Images default to daprio 1.19.2 and are set with -Ddaprd.image, -Dplacement.image and
 * -Dscheduler.image, so the same tests run against a single image that ships all three binaries.
 */
final class DaprTestSidecar implements AutoCloseable {

  // testcontainers-dapr 1.19.1 asserts its images are daprio/*:1.19.1; any other image is
  // declared a compatible substitute for those.
  private static DockerImageName image(String property, String fallback, String substituteFor) {
    return DockerImageName.parse(System.getProperty(property, fallback))
        .asCompatibleSubstituteFor(substituteFor);
  }

  private final Network network = Network.newNetwork();
  private final DaprSchedulerContainer scheduler;
  private final DaprPlacementContainer placement;
  private final DaprContainer daprd;
  private final PrintWriter log;

  DaprTestSidecar(String appId) throws IOException {
    log = new PrintWriter(new FileWriter("target/daprd-" + appId + ".log"), true);
    scheduler =
        new DaprSchedulerContainer(
                image("scheduler.image", "daprio/scheduler:1.19.2", "daprio/scheduler:1.19.1"))
            .withNetwork(network)
            .withNetworkAliases("scheduler")
            // etcd data on tmpfs: nothing to write to the Docker disk.
            .withTmpFs(Map.of("/default-dapr-scheduler-server-0", "rw,mode=1777"));
    placement =
        new DaprPlacementContainer(
                image("placement.image", "daprio/placement:1.19.2", "daprio/placement:1.19.1"))
            .withNetwork(network)
            .withNetworkAliases("placement");
    daprd =
        new DaprContainer(image("daprd.image", "daprio/daprd:1.19.2", "daprio/daprd:1.19.1"))
            .withAppName(appId)
            .withNetwork(network)
            .withPlacementContainer(placement)
            .withSchedulerContainer(scheduler)
            .withComponent(
                new Component(
                    "kvstore", "state.in-memory", "v1", Map.of("actorStateStore", "true")))
            .withLogConsumer(frame -> log.print(frame.getUtf8String()));
    scheduler.start();
    placement.start();
    daprd.start();
  }

  /** Client and runtime properties that point at this sidecar. */
  Properties properties() {
    return new Properties(
        Map.of(
            "dapr.http.endpoint", daprd.getHttpEndpoint(),
            "dapr.grpc.endpoint", daprd.getGrpcEndpoint()));
  }

  @Override
  public void close() {
    daprd.stop();
    placement.stop();
    scheduler.stop();
    network.close();
    log.close();
  }
}
