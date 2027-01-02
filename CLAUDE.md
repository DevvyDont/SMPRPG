# CLAUDE.md

This file guides Claude Code (and other AI assistants) when working in this repository.

**The canonical project guide is [`AGENTS.md`](AGENTS.md)** — project overview, tech stack,
build/run/verify commands, architecture, source layout, coding conventions, and the
Minecraft-version-bump checklist all live there. Read it first.

@AGENTS.md

## Notes specific to Claude Code

- **Verify every change with `./gradlew build`**, which includes the unit tests. Also run
  `./gradlew smokeTest` when behaviour changes. Do not report a change as done until both pass.
- On Windows / PowerShell, invoke the wrapper as `.\gradlew`.
- Kotlin files live under `src/main/java/` (single source root) — don't relocate them.
- See `CONTRIBUTING.md` for the human-oriented contribution guide; where it and `AGENTS.md`
  overlap, `AGENTS.md` is authoritative.
