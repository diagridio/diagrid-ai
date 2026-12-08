#!/usr/bin/env python3
"""Tests for the session-comparison gate.

Run: python3 scripts/test_check_session_comparison.py
"""

from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from check_session_comparison import metrics_rows, verdict  # noqa: E402
from session_metrics import COLUMNS  # noqa: E402

HEADER = "| " + " | ".join(COLUMNS) + " |"
DIVIDER = "|" + "---|" * len(COLUMNS)
MAIN = "| claude | opus | 0.9.1 | 1,000 | 200 | 10 | 8 / 6 / 0 / 0 | 2 | diagrid-setup (900) | 3m 10s |"
BRANCH = "| claude | opus | 0.9.2 | 900 | 190 | 9 | 7 / 5 / 0 / 0 | 2 | diagrid-setup (900) | 2m 50s |"
CODEX = "| codex | gpt | - | - | - | - | 1 / 1 / 0 / 0 | 1 | none (0) | - |"
TWO = f"## Before and after\n\nmain\n{HEADER}\n{DIVIDER}\n{MAIN}\n\nbranch\n{BRANCH}\n"


def main() -> int:
    skill, command, other = ["skills/a/SKILL.md"], ["commands/try-agent.md"], ["README.md", "scripts/x.py"]
    cases = [
        ("skill change, no comparison", verdict(skill, "Fixes a thing."), False),
        ("command change, no comparison", verdict(command, ""), False),
        ("skill change, one row", verdict(skill, f"{HEADER}\n{DIVIDER}\n{MAIN}\n"), False),
        ("skill change, header only", verdict(skill, f"{HEADER}\n{DIVIDER}\n"), False),
        ("skill change, two rows", verdict(skill, TWO), True),
        ("command change, two rows", verdict(command, TWO), True),
        ("rows from two clients", verdict(skill, f"{MAIN}\n{CODEX}\n"), True),
        ("one valid row and one with a wrong cell count", verdict(skill, f"{MAIN}\n| claude | opus |\n"), False),
        ("one valid row and one from an unknown client",
         verdict(skill, f"{MAIN}\n{BRANCH.replace('claude', 'bard', 1)}\n"), False),
        ("no gated file, no comparison", verdict(other, ""), True),
        ("no files at all", verdict([], ""), True),
        ("indented rows still count", verdict(skill, f"  {MAIN}\n  {BRANCH}\n"), True),
    ]

    assert len(metrics_rows(TWO)) == 2, "header and divider must not count as rows"

    failures = 0
    for name, problem, should_pass in cases:
        ok = (problem is None) == should_pass
        failures += not ok
        print(f"  {'ok  ' if ok else 'FAIL'}  {name}")
    print()
    if failures:
        print(f"{failures} of {len(cases)} session-comparison tests failed", file=sys.stderr)
        return 1
    print(f"all {len(cases)} session-comparison tests passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
