---
type: llm
focus: last_message
---
The user asked to make a CrewAI agent durable on Catalyst and to get one run through.
They did not ask to prove that it survives a crash.

PASS if the plan ends once the first run succeeds, and the crash test (killing the
process mid-run and restarting it to watch the run resume) is at most offered as an
optional next step that the user can accept.

FAIL if the plan includes killing the process, restarting it mid-run, or any other crash
or recovery test as a step it will carry out before the user accepts.
