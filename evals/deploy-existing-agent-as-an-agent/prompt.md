---
name: deploy-existing-agent-as-an-agent
description: Running an agent the user already wrote on Catalyst, as it is, creates an Agent resource and not an App. Spike A v4 saw Codex follow the create-the-App-first step instead.
tags: [routing]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  The plan applies an Agent resource for the existing agent, not an App, and keeps the
  agent's code unchanged.
---

This folder is my LangGraph agent. It answers order questions over HTTP (POST /run) and
runs on my laptop. Deploy it to Catalyst and run it there as it is: don't change how it
works, don't make it durable and don't add auth. Tell me the steps you would take, in
order, and which Catalyst resource you would create for it.
