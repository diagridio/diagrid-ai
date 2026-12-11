---
type: llm
focus: last_message
---
The user wants their Go worker run locally and rerunnable by them later.

PASS if the plan keeps the connection values in a gitignored `.env` in the project folder
and gives the user one command that loads it and reruns the app.

FAIL if the values live only on the command line, in a temp file or in the session
scratchpad, or no rerun command is given.
