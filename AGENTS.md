# Working on KA-Barbershop

- Use Java 21, Swing and AWT, Maven, PostgreSQL, and JDBC. Keep the architecture small enough to explain in a university review.
- Preserve the seven original paths from the academic baseline byte-for-byte. See [the inventory](docs/FINDINGS.md). Add future database migrations as separate files.
- Consult the repository skills under `.agents/skills/`. Use `swing-ui-design` for native UI, `jdbc-integrity` for persistence, `persistent-planning` for checkpoints, and `token-efficiency` for research. Use UI/UX Pro Max for general design guidance within the project stack.
- Use `scripts/setup-cloud.sh` to prepare a Debian 13 Codex Cloud workspace. Run `scripts/verify-foundation.sh` to build and check PostgreSQL, JDBC, and Swing. The smoke check owns its disposable database and display.
- Track phase state in [the plan](docs/TASK_PLAN.md), [progress](docs/PROGRESS.md), [findings](docs/FINDINGS.md), and [build status](docs/BUILD_STATUS.md). Verify published branch SHAs against local commits. Avoid force-pushes.
