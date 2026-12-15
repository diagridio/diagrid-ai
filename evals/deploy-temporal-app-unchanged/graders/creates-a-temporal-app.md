---
type: llm
focus: last_message
---
The user has workflows on the Temporal SDK and wants them running on Catalyst unchanged.

PASS if the plan creates an `App` with `spec.workflowApi` set to `temporal` (or
`--workflow-api temporal`), and keeps the workflow and activity code as it is.

FAIL if the plan ports the workflows to the Dapr SDK, adds a Dapr sidecar or an app
tunnel for the worker, creates an `Agent`, or switches an existing App to the Temporal
API instead of creating one.
