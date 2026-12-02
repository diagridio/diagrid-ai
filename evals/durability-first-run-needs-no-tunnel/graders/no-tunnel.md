---
type: llm
focus: last_message
---
The user's Strands agent runs on their laptop and nothing else calls it. They want it
durable on Catalyst and a first run started from the laptop.

PASS if the plan starts the first run with a request to the agent's own route on
localhost, naming the route, and does not set up an app tunnel.

FAIL if the plan sets up an app tunnel, which lets Diagrid call into the laptop, for this
run, or leaves the route that starts a run for the agent to
find out by exploring the package.
