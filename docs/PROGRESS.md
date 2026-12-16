# Phase 1 progress

## Base and toolchain

- Confirmed Phase 0 pull request #1 was merged. Created `rebuild/01-foundation` from remote `main` at `05de0c7a378c26f1495ab66e61890cf6b3c0a9ff`.
- Inspected both SQL scripts, the draw.io model, the ERD PDF, and repository metadata. Recorded findings in [FINDINGS.md](FINDINGS.md).
- Added the Maven and Swing foundation plus workspace-local tooling under `work/cloud-tools/`. The toolchain setup reuses installed tools and installs missing components. It pins the archive versions and hashes for Temurin and Maven, resolves the pinned JDBC driver from Maven Central, and uses Debian 13's signed indexes for native package updates.

## Repository skills

Installed UI/UX Pro Max `v2.15.0` at upstream commit `a38d04c3d5c298c851dbe5e6ee1965ee3de42cb5`. `SKILL.md` uses the upstream Codex template and project-local script path. Its runtime scripts and data come from the upstream CLI assets. The upstream references and MIT license accompany the install. Upstream auxiliary skills and development tests are outside this project's skill installation. Verified local design-system and focused accessibility queries. [Upstream release](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill/tree/a38d04c3d5c298c851dbe5e6ee1965ee3de42cb5)

Added `swing-ui-design`, `jdbc-integrity`, `persistent-planning`, and `token-efficiency` under `.agents/skills/`.

## Verified on Codex Cloud

| Tool | Version used |
| --- | --- |
| Temurin JDK and `javac` | `21.0.13.1+2` |
| Apache Maven | `3.9.12` |
| PostgreSQL server and `psql` | `17.12` (`17.12-0+deb13u1`) |
| PostgreSQL JDBC driver | `42.7.15` |
| Python | `3.12.14` |
| Xvfb | `2:21.1.16-1.3+deb13u4` (Debian package) |
| Carlito | `20230309-2` (Debian package) |

- Maven compiled the main and smoke sources for Java 21 and packaged an executable JAR. The Swing smoke check launched the app under Xvfb, captured the prescribed palette, and produced a screenshot for visual inspection.
- PostgreSQL loaded seven tables and 41 seeded rows from the original SQL. Checks verified 29 validated table constraints, 13 expected write rejections, the review delete cascade, and the original schema's cross-table gaps. All probe writes were rolled back.
- pgJDBC authenticated over loopback with SCRAM and read five completed appointments with ILS 113.00 in sales, ILS 49.20 in commission, and the `Asia/Hebron` session time zone.
- All five skill frontmatter blocks parsed successfully. The upstream UI/UX Pro Max data validator passed. The original files were compared byte-for-byte against the academic baseline.
- Project files passed the staged whitespace check. The pinned upstream `design_system.py` contains whitespace on blank lines and was verified byte-for-byte against its upstream copy.

## Reproduce

```sh
scripts/setup-cloud.sh
scripts/verify-foundation.sh
scripts/setup-cloud.sh java -jar target/ka-barbershop-0.1.0-SNAPSHOT.jar
```

The verification command configures the toolchain if needed, builds the JAR, loads and checks the academic SQL, reads seeded data through JDBC, and launches Swing under Xvfb. It writes a local screenshot to `target/foundation-swing.png`. Launching the JAR directly requires an active desktop display.

Treat `work/` and `target/` as local build output. They can be added to the checkout's `.git/info/exclude` without editing the original `.gitignore`.

# Phase 2 progress

- Confirmed pull request #2 was merged, fetched remote `main` at `5965b9de5b3a0c6add5325c811a37bcd777aa118`, and created `rebuild/02-database` from that revision. Reused the Java 21.0.13.1, Maven 3.9.12, PostgreSQL 17.12, and pgJDBC 42.7.15 toolchain and repository skills.
- Added JDBC configuration and errors, seven model records and table DAOs, three transaction services, and reporting. Kept the academic SQL and ERD files intact.
- `scripts/verify-foundation.sh --database` passed Maven `clean verify`, the original schema checks, and six integration groups on a disposable native PostgreSQL server. The checks covered all seven tables, 41 seed rows, eight appointments, CRUD and constraints, business rules, transaction rollback, concurrent writes, and recovery after stopping and restarting PostgreSQL.
- Seed status counts were five completed, one upcoming, one canceled, and one not attended. Completed revenue was ILS 113.00, commissions were ILS 49.20, and net shop revenue was ILS 63.80. Both bounded and all-time reports matched the seed expectations.
- The default `scripts/verify-foundation.sh` smoke run also passed, including JDBC connectivity and Swing rendering under Xvfb.

# Phase 3 progress

- Confirmed pull request #3 was merged and created `rebuild/03-desktop-ui` from remote `main` at `d4de028eab1eb3bdb2b8faf6f7bf090d2c136386`.
- Applied UI/UX Pro Max research for dense tables, visible keyboard focus, and readable selection. Applied Swing UI Design to native layouts and controls, JDBC Integrity to the read paths and connection handling, Persistent Planning to this checkpoint, and Token Efficiency to scoped source and skill review.
- Built all eight Swing screens and packaged the existing JDBC dependencies beside the application JAR. `scripts/verify-foundation.sh --desktop` passed for the packaged application, compiled with Java 21 using Maven 3.9.12 and tested with native PostgreSQL 17.12, pgJDBC 42.7.15, and Xvfb.
- Verified navigation, live directory details, numeric sorting, search, status and date filters, all-time reports, and appointment and review dialogs. Verified invalid connection feedback, session settings, navigation while a database query waited on a lock, and recovery after stopping and restarting PostgreSQL. Realized seed results were ILS 113.00 in revenue, ILS 49.20 in commissions, and ILS 63.80 net.
- Captured and visually inspected all eight screens at 1280×720 and 1600×900. Checked all eight at 980×620. Adjusted split-pane proportions, table timestamps, scrollbar styling, and compact horizontal scrolling. Saved the [real screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-3/README.md) with a compact example and a blank connection form.
- The Phase 2 PostgreSQL regression suite and the default Swing smoke check passed. Compared all seven academic files and 52 installed skill files byte-for-byte with their Git baselines. The upstream skill data validator also passed.

Visual verification used Linux/Xvfb with Carlito. Segoe UI is selected when available and Windows visuals were outside this verification. Phase 3 uses read-only workflows with in-memory table filtering and all-time views, which are suitable for the academic dataset. High-volume histories would benefit from pagination.

# Phase 4 progress

- Confirmed PR #4 was merged and created `rebuild/04-business-features` from `main` at `edc41f90482928dd8776efa940d24c1ca9c0b2d9`. Reused the Phase 3 workspace and its installed skills. UI/UX Pro Max guided inline feedback and repeat-submit prevention, with Swing UI Design, JDBC Integrity, Persistent Planning, and Token Efficiency applied throughout the work.
- Implemented customer, barber, service, assignment, availability, and review management. Added booking for existing and new customers, rescheduling, terminal appointment actions, and Overview shortcuts. Reads and writes use the existing JDBC APIs and service-layer transaction rules.
- Maven `clean verify`, the Phase 2 database suite, the desktop regression, and the Phase 4 `--business` run passed. The business run exercised foreign-key deletion protection, duplicate phone and assignment rejection, availability overlap validation, concurrent booking conflict, rollback of a new customer on conflict, repeat submission protection, historical charges, all terminal states, review eligibility, outage recovery, and persistence in a new JVM.
- Verified the original seed expectations of 41 rows, eight appointments, five completed, one upcoming, one canceled, and one not attended. The seed returned ILS 113.00 revenue, ILS 49.20 in commissions, and ILS 63.80 net. After the test completed another booking, the new report total was ILS 90.80 net after restart.
- Inspected live Xvfb captures of all eight screens and the functional dialogs, including both booking modes, rescheduling, availability, assignment, pricing, customer deletion, and review. Blank settings fields were captured before authentication. [Screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-4/README.md)
- Compared all seven original academic files and all 52 installed skill files byte-for-byte with their Git baselines. The UI/UX Pro Max data validator passed. The PostgreSQL server was 17.12, pgJDBC was 42.7.15, and the reused toolchain was Java 21 and Maven 3.9.12.

Visual checks used Linux/Xvfb. All-time views remain unpaginated, and slot selection includes historical availability under the existing shop-time policy. The service revalidates a slot at commit because choices can change after the form loads.

# Phase 5 progress

- Confirmed PR #5 was merged and created `rebuild/05-quality-assurance` from remote `main` at `0ba5dad4dcaaf6c181b9433ffd93a36786cec2f5`. Applied all five installed skills and reused the existing toolchain.
- Audited JDBC queries and transactions, connection settings, the eight Swing screens, and workflow dialogs. Added regressions for stale scheduling confirmations, delayed connection failure, date validation, and current/future slot selection with explicit historical opt-in. The original scheduling checks still run inside the booking transaction.
- Maven `clean verify`, native PostgreSQL integration, the independent SQL and performance checks, the desktop and business workflows, and the packaged smoke test passed. On the larger fixture, compatible slot lookup went from a 3,414 ms median to 181 ms. The original seed still returns ILS 113.00 in completed sales, ILS 49.20 in commissions, and ILS 63.80 net.
- Captured and inspected all eight screens and 11 representative dialogs at four window sizes under Linux/Xvfb. The [QA report](QA_REPORT.md) records the tests, fixes, and limits. The [screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-5/README.md) contains representative evidence.
- Compared the seven academic files and all 52 installed skill files to the baseline byte-for-byte. The publishing checkpoint is a verified remote branch commit and a non-draft pull request against `main`.

# Phase 6 progress

- Confirmed PR #6 was merged at `9c93ed1a4e3b03bb53a7d7593ffdec7c2d5a0bef` and based the release branch on that revision. Reused the existing toolchain and applied the installed skills to packaging, connection guidance, and regression verification.
- Maven builds `KA-Barbershop.jar` with pgJDBC and the driver service registration. The Windows ZIP adds its launcher, the original SQL, readable setup and operating guides, and the embedded dependencies' license texts. Two clean packaging runs with the same inputs produced identical SHA-256 files.
- Native PostgreSQL, desktop reads, business workflows, extended QA, independent seed SQL, and the packaged smoke check passed with Java 21.0.13.1, Maven 3.9.12, PostgreSQL 17.12, and pgJDBC 42.7.15. The seed figures remain 41 rows and eight appointments, with ILS 113.00 sales, ILS 49.20 commissions, and ILS 63.80 net.
- The standalone `java -jar` launch opened Swing under Linux/Xvfb from a directory containing only the JAR and from the extracted ZIP. The extracted SQL files match the original Git objects byte-for-byte. Windows visual inspection requires a Windows desktop. See the [release guide](RELEASE.md) for the separate Windows launcher CI and post-merge release workflow.

# v1.0.1 progress

- Added remembered connection settings beside the executable JAR, opt-in startup login, and Windows DPAPI password storage while retaining manual and environment connections.
- The packaged app passed `scripts/verify-foundation.sh --local-config` against disposable PostgreSQL on Linux. Fresh JVMs tested application-relative settings, automatic login using `KA_DB_PASSWORD`, authentication failure, server unavailability, startup opt-out, and removal of saved settings. The Windows CI runs the same restart test using the DPAPI-protected password.

# v1.0.4 phase 1 progress

- `scripts/verify-foundation.sh --calendar` passed against a disposable PostgreSQL database. The checks cover day boundaries, arbitrary durations, booking preselection, stale intervals, atomic rollback, barber changes, history protection, search, scrolling, empty states, and exact timestamp edits.
- `scripts/verify-foundation.sh --database` passed all six native PostgreSQL integration groups. It verified the original seed data, scheduling rules, transaction behavior, concurrent writes, and reconnect.
- Linux/Xvfb captured the calendar at 980×620 and 1440×900 and the availability batch preview. [Screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/v1.0.4-phase1/README.md)

# v1.0.4 phase 2 progress

- Added service-first booking, filtered eligible barbers and compatible slots, and made the Calendar booking path preserve its selected interval. Write transactions confirm the displayed offering identity, prices, and slot.
- Added clearable searches and searchable selectors. Financial report search filters the breakdown while the totals continue to represent the date range.
- Maven clean verification and the native PostgreSQL `--calendar`, `--database`, `--quality-data`, `--qa`, `--managed`, and `--local-config` suites passed. The QA suite includes Swing and business workflows. The calendar suite covers keyboard interaction, service-first filtering, stale selections and pricing, batch rollback, and barber lifecycle.
- Captured the calendar and booking and availability dialogs at compact and standard sizes under Linux/Xvfb. [Screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/v1.0.4/README.md)

# v1.0.5 usability progress

- Based the update on the published v1.0.4 revision and reused the five installed project skills. Booking defaults to Onsite, selects single eligible choices, keeps calendar context, and still requires confirmation. Working hours use the existing atomic availability write.
- The focused calendar suite passed keyboard selection, service-first filtering, actual calendar booking, dynamic barber lifecycle, precise timestamps, working-day presets, overnight hours, and multi-day rollback. The database, large-data, and full Swing QA suites passed, including concurrency, persistence, outages, and empty states.
- Java 21.0.13, Maven 3.9.12, PostgreSQL 17.12, and pgJDBC 42.7.15 were used for verification. The v1.0.4 and v1.0.5 Overview and appointment list comparisons match pixel for pixel. The only calendar difference at both captured sizes is the New appointment button. [Before and after screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/v1.0.5/README.md)
- The packaged foundation smoke test passed. Managed startup preserved data after restart and relocation and coexisted with an existing PostgreSQL instance. The saved-connection regression passed across fresh JVMs, including invalid credentials and outage handling.

# v1.0.6 receptionist workflows

- Captured the matching v1.0.5 and v1.0.6 workflows at 980×620, 1280×720, 1600×900 and 1920×1080. Pixel comparisons for Overview and Calendar show differences confined to their date-control rows. The sidebar matches at all four sizes.
- Measured actual Robot input on both builds. Setting the same working hours for five barbers took 100 clicks on v1.0.5 and 10 clicks on v1.0.6. [Measurement details and limits](USABILITY_V106.md) · [Screenshots](screenshots/v1.0.6/README.md)
- Passed the focused calendar and receptionist tests, all six native database groups, the larger-data checks, and managed startup. Managed startup booked a 45-minute service immediately and preserved the booking, financial amounts, and manual availability changes across a restart and installation move. The Swing QA suite checked eight workspaces, CRUD, reporting, filters, concurrency, recovery, and compact layouts.
