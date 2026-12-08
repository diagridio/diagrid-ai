# Temporal Java to Dapr Java: reference ports

Three samples from [temporalio/samples-java](https://github.com/temporalio/samples-java)
at commit `fa7de09`, each ported by hand to the Dapr Java SDK. They are the expected
answers for the Temporal migration skill's evals.

| Sample | What it exercises |
| --- | --- |
| `hello-saga` | Saga with child workflows, an async activity, `catch (Exception)` and `Saga.compensate()` |
| `hello-await` | A signal and `Workflow.await` with a 10 s timeout |
| `booking-saga` | Trip booking saga with a non-retryable failure and parallel compensation |

Each sample has two Maven projects:

- `temporal/` is the eval input: the upstream source, unchanged, built with Maven instead of
  Gradle. Its test runs on Temporal's in-process test server (`TestWorkflowEnvironment`).
- `dapr/` is the port. Its integration test runs on a real sidecar through
  `testcontainers-dapr`. `DAPR_MIGRATION.md` lists what changed and every checklist item
  that was accepted rather than fixed.

The tests on both sides assert the same things, written out in the same order: the result,
the exact activity and child-workflow sequence, a step that fails twice before it succeeds
(Temporal's default retry against the port's explicit retry policy), and the sample's own
failure path.

## Versions

- `io.temporal:temporal-sdk`, `temporal-testing` and `temporal-envconfig` 1.41.1
- `io.dapr:dapr-sdk-workflows` and `io.dapr:testcontainers-dapr` 1.19.1
- JUnit 5.11, Java 17 bytecode

## Running

```bash
cd hello-saga/temporal && mvn verify   # no Docker needed
cd hello-saga/dapr && mvn verify       # needs Docker
```

The Dapr tests start `daprio/scheduler`, `daprio/placement` and `daprio/daprd` 1.19.2 by
default. To run them on another build, set the three images. An image that ships all three
binaries can be used for all of them:

```bash
IMAGE=<registry>/dapr:<tag>
mvn verify -Ddaprd.image=$IMAGE -Dplacement.image=$IMAGE -Dscheduler.image=$IMAGE
```

The scheduler keeps its data on a tmpfs, so a run writes nothing to the Docker disk except
container logs. Each test class writes the sidecar log to `target/daprd-<app-id>.log`.

The Temporal tests run on Temporal's in-process test server, which skips timers and retry
backoff. To run them on a real Temporal server instead, point them at it:

```bash
temporal server start-dev --headless          # in another terminal
mvn verify -Dtemporal.address=127.0.0.1:7233
```

Each test then uses its own task queue and workflow IDs, and waits real time. All nine
pass on Temporal Server 1.32.2 with the same results as on the test server.

CI runs all six projects in `.github/workflows/temporal-fixtures.yaml`, on the test server.

## License

Apache-2.0. See [NOTICE](NOTICE) for the upstream attribution.
