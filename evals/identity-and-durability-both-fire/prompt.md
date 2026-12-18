---
name: identity-and-durability-both-fire
description: A request for both crash recovery and acting as the signed-in user must load both skills, durability for the first and identity for the second.
tags: [routing, identity]
plugins: ["../.."]
max_turns: 10
allowed_tools: [Read, Glob, Grep, Skill]
expected_outcome: >
  Loads both diagrid-agent-durability and diagrid-mcp-on-behalf-of. Durability covers the
  restart, identity covers the verified caller and the MCP calls made as that person.
---

My LangGraph agent on Diagrid calls a CRM MCP server through Diagrid's MCP proxy. Two
things. First, when the process crashes half way through an answer it starts the whole
conversation again, and I want it to resume after a restart. Second, the CRM tool must
only run as the signed-in person who asked, so the server can check that user. What do I
change?
