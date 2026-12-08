# AGENTS.md

Guidance for coding agents working in this repo. It holds the Diagrid plugin: skills in `skills/`, commands in `commands/`, and evals in `evals/`.

## Changing a skill or command

A change under `skills/` or `commands/` can make the connect-an-agent flow slower again: an extra question, a serial tool call, a longer skill. The evals grade correctness only, so the pull request must show the cost before and after.

Before you open such a pull request:

1. Run the connect-an-agent case on `main` and note the row:
   `python3 scripts/session_metrics.py --latest` (add `--client codex` or `--client copilot` for those clients).
2. Run the same case on your branch and note its row.
3. Paste both rows into the PR description under a `Before and after` heading, labelled `main` and `branch`. Each row is the table row the script prints, with the same columns.

The `session-comparison` check fails the pull request when the description has fewer than two distinct such rows (the same row pasted twice counts once). It checks that they are there, not what they say; the reviewer judges the numbers.

## Other checks

- Skills and commands changes also need a `version` bump in `.claude-plugin/plugin.json`.
- Run the linters before pushing: `python3 scripts/lint_skills.py`.
