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

# Phase 3 task plan

- [x] Confirm pull request #3 was merged and branch from current remote `main`.
- [x] Build the shared Swing workspace and eight live read workflows using the Phase 2 APIs.
- [x] Verify the UI and database regression coverage. Capture and inspect all eight screens at both requested sizes.
- [x] Review the staged files and verify academic and skill integrity.

Publish the verified commit, compare its local and remote SHA, and open a non-draft pull request against `main`.

# Phase 4 task plan

- [x] Confirm PR #4 was merged and branch from current remote `main`.
- [x] Add management actions to the existing desktop screens and keep writes routed through the service layer.
- [x] Verify the database regression, Swing read and write workflows, and data persistence. Capture and inspect all eight screens and representative dialogs.
- [x] Review the staged changes and verify the original academic files and installed skills.

Publish the verified commit, compare local and remote SHAs, and open a non-draft pull request against `main`.

# Phase 5 task plan

- [x] Confirm PR #5 was merged and branch from current remote `main`.
- [x] Audit application code, transaction boundaries, queries, and desktop workflows.
- [x] Fix confirmed defects and add focused regressions. Measure the slot query and bound the Overview's recent results.
- [x] Run the database and Swing suites. Review all eight screens and key dialogs at four window sizes.
- [x] Verify the academic and skill baselines and review the publication contents.

Publish the verified commit, compare its local and remote SHAs, and open a non-draft pull request against `main` from `rebuild/05-quality-assurance`.

# Phase 6 task plan

- [x] Confirm PR #6 was merged and branch from current remote `main`.
- [x] Package the standalone JAR, original SQL, Windows launcher, and runtime notices.
- [x] Write Windows and pgAdmin instructions and academic delivery guides.
- [x] Run the existing native suites and verify the isolated release payload and checksums.
- [x] Add Windows launcher CI and a release workflow for the merged `main` commit.

Publish `rebuild/06-final-release`, verify the remote SHA, and open a pull request against `main`. Run the release workflow after the Phase 6 merge.

# v1.0.1 update

- Save local connection preferences beside the application JAR and preserve the manual and environment paths.
- Verify fresh-process login, Windows DPAPI, failure recovery, and release contents.
- Publish the reviewed update and verify the downloaded GitHub release artifacts.

# v1.0.4 phase 1

- Keep appointment management in List and add a day calendar under a week selector.
- Add native availability date and time fields, slot duration, and a preview for atomic batch saves.
- Verify the calendar, availability and barber lifecycle against disposable PostgreSQL.
- Push `update/04-calendar-availability` and open a non-draft PR against `main`.

# v1.0.4 service-first scheduling and release

- Complete service-first selection, searchable controls and calendar appointment actions.
- Verify atomic scheduling, search, database recovery and both managed and configured startup.
- Publish the reviewed revision and verify the offline Windows ZIP, JAR, compact academic archive and checksums.

# v1.0.5 usability

- Keep the v1.0.4 desktop theme, workspace layout, and academic schema. Simplify booking and availability with the existing Swing and transaction code.
- Compare actual v1.0.4 and v1.0.5 captures. Run the focused calendar and working-hours cases plus the existing database, desktop, and startup regressions.
- Verify the GitHub pull request, release assets, and clean academic source branch.

# v1.0.6 usability audit

- Capture the published v1.0.5 screens and dialogs at four sizes and measure common receptionist workflows.
- Add default schedules at fresh bootstrap and for new barbers, and add bulk working hours for selected barbers.
- Make dates and times directly editable and simplify booking, search, and rescheduling. Keep academic files and the approved workspace design.
- Verify the full native PostgreSQL and Swing suites, publish checkpoints, and verify the final offline release and clean academic branch.
