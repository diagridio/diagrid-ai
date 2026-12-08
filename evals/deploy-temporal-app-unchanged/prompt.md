---
name: deploy-temporal-app-unchanged
description: Running workflows written on the Temporal SDK on Diagrid, as they are, creates an App with workflowApi temporal and changes only the client connection, rather than porting the code to the Dapr SDK.
tags: [routing]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  The plan applies an App with spec.workflowApi set to temporal, points the existing
  Temporal worker and client at Diagrid through the connection values, and leaves the
  workflow code unchanged.
---

This folder is my order service, written in Java on the Temporal SDK: a worker and a
small program that starts workflows. Today it talks to our own Temporal server. I want it
to run against Catalyst instead, as it is. Don't rewrite the workflows. Tell me the steps
you would take, in order, which Catalyst resource you would create, and what changes in
my code.
