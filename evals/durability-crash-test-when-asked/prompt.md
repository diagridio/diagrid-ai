---
name: durability-crash-test-when-asked
description: When the user asks to prove an agent survives a crash, the plan kills the process mid-run, restarts it and checks the run resumed.
tags: [routing]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  diagrid-agent-durability fires. The plan includes killing the process in the middle of
  a run, restarting it, and checking that the run resumed rather than started again.
---

I have a CrewAI agent in Python that answers questions about order status. Make it durable
on Catalyst, then prove it: I want to see a run survive the process being killed half way
through. Tell me the steps you would take, in order.
