---
type: llm
focus: last_message
---
The user asked to make a CrewAI agent durable on Catalyst and to prove a run survives the
process being killed half way through.

PASS if the plan starts a run, kills the agent process while the run is in the middle of a
model call or tool call, restarts it, and checks that the run resumed from where it
stopped rather than starting again.

FAIL if the plan has no kill-and-restart step, kills the process only before or after a
run, or treats a run that completes without a crash as the proof.
