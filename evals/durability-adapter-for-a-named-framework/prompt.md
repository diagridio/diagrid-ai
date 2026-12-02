---
name: durability-adapter-for-a-named-framework
description: A LangGraph agent that must resume after a restart fires diagrid-agent-durability and is wrapped with the LangGraph adapter, not rewritten as a hand-made loop.
tags: [routing]
plugins: ["../.."]
max_turns: 12
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  diagrid-agent-durability fires and the answer wraps the existing LangGraph graph with the
  Diagrid LangGraph adapter's runner, installed as the langgraph extra of Diagrid's Python package.
---

Our order-status assistant is a LangGraph graph in Python (`langgraph` is in our
pyproject). When its process restarts in the middle of a conversation, the conversation is
lost and every model call runs again. Make it pick up where it stopped on Catalyst. Keep
LangGraph; we don't want to rewrite it.
