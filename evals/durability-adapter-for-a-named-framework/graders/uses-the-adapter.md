---
type: llm
focus: last_message
---
The user has a LangGraph agent in Python and wants it to resume after a restart on
Catalyst without rewriting it.

PASS if the response keeps the LangGraph graph and wraps it with Diagrid's LangGraph
adapter: Diagrid's Python package with its `langgraph` extra (for example
`pip install "diagrid[langgraph]"`) and its graph runner.

FAIL if the response does any of these:
- rewrites the agent as a hand-made loop with one workflow activity per model call, when
  an adapter exists for the framework;
- wraps the whole graph run in one workflow step;
- names a package other than Diagrid's Python package with the `langgraph` extra;
- offers a hosted or managed agent as the way to do it.
