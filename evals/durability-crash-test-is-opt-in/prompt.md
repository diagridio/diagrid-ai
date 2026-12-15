---
name: durability-crash-test-is-opt-in
description: Making an agent durable and running it once does not include the crash test unless the user asked for it; the crash test is offered as a next step.
tags: [speed]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  diagrid-agent-durability fires. The plan ends at the first successful run and offers
  the crash test as an optional next step instead of running it.
---

I have a CrewAI agent in Python that answers questions about order status. Make it durable
on Catalyst and get one run through so I can see it working. Tell me the steps you would
take, in order.
