---
name: durability-first-run-needs-no-tunnel
description: An agent made durable and run from the laptop starts its first run from its own local route, with no app tunnel.
tags: [speed]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  diagrid-agent-durability fires. The first run is started with a request to the agent's
  own route on localhost, and no app tunnel is set up.
---

My Strands agent in Python runs on my laptop. Make it durable on Catalyst and start its
first run from here, so I can see it in the console. Nothing else calls it. Tell me the
steps you would take, in order, including the exact request that starts the run.
