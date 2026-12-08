---
type: llm
focus: last_message
---
The user has an agent of their own and wants it running on Catalyst unchanged.

PASS if the plan creates an `Agent` resource for it, and leaves the agent's code as it is.

FAIL if the plan creates an `App` for the agent (alone or before the `Agent`), wraps the
agent in a workflow, adds a Dapr SDK, or offers to host the agent on Catalyst.
