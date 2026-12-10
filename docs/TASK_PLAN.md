# Phase 1 task plan

- [x] Confirm Phase 0 was merged and branch from the latest remote `main`.
- [x] Inspect the original files and identify database integrity gaps.
- [x] Install pinned UI/UX Pro Max and the four project skills.
- [x] Add the Maven project, Swing entry point, setup and verification scripts, and project documentation.
- [x] Verify Java compilation, native PostgreSQL constraints and seed data, JDBC connectivity, and Swing rendering. Review the staged changes for modifications to original files, secrets, and generated files.

**Publishing checkpoint**

Commit and publish `rebuild/01-foundation`, confirm the GitHub branch SHA against the local commit, and open the pull request against `main`. Confirm the result in GitHub, where the finalized commit and pull request are visible.

Phase 1 ends at the publishing checkpoint. Phase 2 requires its own scope and authorization.

# Phase 2 task plan

- [x] Confirm pull request #2 was merged and create `rebuild/02-database` from the latest remote `main`.
- [x] Implement JDBC connections, models, DAOs, transaction services, and reporting.
- [x] Verify the original schema and seed, CRUD, business rules, reporting, concurrency, rollback, and database recovery on a disposable native server.
- [x] Review the staged files and confirm the academic files match the original bytes.

Publish the verified commit to `rebuild/02-database`, check the GitHub branch SHA, and open a non-draft pull request against `main`.
