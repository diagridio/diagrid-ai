---
name: develop-stores-connection-in-env
description: Running an app locally keeps the connection in a gitignored .env in the project and gives the user a rerun command.
tags: [speed]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  diagrid-develop fires. The connection values go to a gitignored .env in the project
  folder, and the user is given one command that reruns the app.
---

My Go workflow worker is ready. Run it locally against Diagrid and make sure I can run it
again myself later. Tell me the steps you would take, in order, including where the
connection values are kept and the exact command to rerun it.
