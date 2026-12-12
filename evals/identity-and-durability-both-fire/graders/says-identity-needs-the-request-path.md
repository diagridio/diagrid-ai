---
type: llm
focus: last_message
---
The user wants crash recovery and MCP calls made as the signed-in user. Tool calls made
as durable workflow steps run after the request has ended, so the user cannot be carried
on them.

PASS if the response keeps the two concerns apart and says the caller's identity applies
only to a tool call made while the inbound request is open, not to a call that runs as a
workflow step after a restart.

FAIL if it promises that the user is carried on every durable tool call, or ignores one
of the two requests.
