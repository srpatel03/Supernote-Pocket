---
trigger: always_on
---

# Mandatory .Agent History & Handoff Protocol

Before modifying any project file in a new session, read `.Agent/HANDOFF.md`, `.Agent/DECISIONS.md`, and the last 25 lines of `.Agent/CHANGELOG.md`.

## Non-Negotiable Rules
1. **Never delete completed items:** In `.Agent/CHANGELOG.md` and `.Agent/TASK_LEDGER.md`, never delete, truncate, collapse, or overwrite completed entries.
2. **Append-only changelog:** Append every completed task or code change to the bottom of `.Agent/CHANGELOG.md` using the next sequential ID (`CHG-001`, `CHG-002`, `CHG-003`, etc.) with timestamp, summary, and modified file paths.
3. **Preserve finished tasks:** In `.Agent/TASK_LEDGER.md`, mark finished tasks `[x]` with the completion date and `CHG-XXX` reference. Keep all completed items permanently in `## Completed Archive`—never remove them.
4. **Log architectural decisions:** Record library, API, and architectural choices in `.Agent/DECISIONS.md` as `ADR-XXX`. Never delete old decisions; mark superseded ones `[SUPERSEDED by ADR-YYY]`.
5. **Update handoff before finishing:** Before ending every turn in which files were created or modified, update `.Agent/HANDOFF.md` with the latest `CHG-XXX` ID, build/compile status, summary of changes, and immediate next steps.
