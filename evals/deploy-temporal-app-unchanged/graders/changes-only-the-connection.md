---
type: llm
focus: last_message
---
The code change should be the client connection only.

PASS if the plan points the Temporal client at Catalyst with all of: the project's gRPC
endpoint as the address (port 443), the App's name as the namespace, the App ID's API
token as the API key, and TLS on; and says where those values come from, either by
naming `diagrid_get_connection` or the connection values it returns (`DAPR_GRPC_ENDPOINT`,
`DAPR_API_TOKEN`), without printing a token.

FAIL if it leaves any of the four out, invents a separate Temporal endpoint, or puts a
token in the reply. A placeholder such as `<DAPR_API_TOKEN>` or `$DAPR_API_TOKEN` is not a
token; a real one starts with `diagrid://`.
