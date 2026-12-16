# Build status

## Phase 0 — GitHub publishing verification

The KA-Barbershop rebuild started on 2026-12-10 after access to the previous cloud workspace and its unpublished commits was lost. The rebuild starts from the existing GitHub `main` commit `e4ecc53aec11f3fb72d10f3334477781745bf888`.

The original repository describes a Java desktop barbershop management system. Its files include SQL scripts for the database schema, constraints, and seed data, plus a draw.io diagram and an ERD reference PDF.

This phase records the starting point and uses `rebuild/00-foundation-check` to verify that a commit can be published to GitHub. Dependency installation and application development are outside this phase.

Phase 0 was merged into `main` in [pull request #1](https://github.com/zaqout7/KA-Barbershop/pull/1).

## Phase 1 — Project foundation, skills, and toolchain

Phase 1 adds the Java 21 Maven project, a native Swing settings window, repository-local agent skills, and verification scripts for PostgreSQL, JDBC, and Swing under Xvfb. The baseline is the Phase 0 merge on `main`, `05de0c7a378c26f1495ab66e61890cf6b3c0a9ff`.

Local verification passed for Java compilation, native PostgreSQL schema and seed loading, JDBC connectivity, and Swing rendering. The Phase 1 pull request against `main` is the publishing checkpoint.

See [progress](PROGRESS.md) for the toolchain and verification, [findings](FINDINGS.md) for the original database, and [the plan](TASK_PLAN.md) for the publishing checkpoint.

Phase 1 was merged into `main` in [pull request #2](https://github.com/zaqout7/KA-Barbershop/pull/2).

## Phase 2 — PostgreSQL integration and business logic

The database foundation adds session and environment connection settings, seven table DAOs, transactional catalog, scheduling, and review services, and completed-only financial reporting. Maven and the disposable PostgreSQL integration suite passed. The Phase 2 publishing checkpoint is the pull request from `rebuild/02-database` into `main`.

Phase 2 was merged into `main` in [pull request #3](https://github.com/zaqout7/KA-Barbershop/pull/3).

## Phase 3 — Native Swing desktop

The eight Swing views use the existing PostgreSQL read APIs. The desktop adds live navigation, search, sorting, date filters, details, and session connection settings. See the [verification record](PROGRESS.md#phase-3-progress) and [screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-3/README.md). The publishing checkpoint is the non-draft pull request from `rebuild/03-desktop-ui` into `main`.

Phase 3 was merged into `main` in [pull request #4](https://github.com/zaqout7/KA-Barbershop/pull/4).

## Phase 4 — Functional desktop management

The workspace provides customer, barber, service, assignment, availability, and review management, plus booking, rescheduling, and appointment status workflows. Reports use the saved PostgreSQL data and the Overview provides shortcuts to common actions. See the [verification record](PROGRESS.md#phase-4-progress) and [screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-4/README.md).

Phase 4 was merged into `main` in [pull request #5](https://github.com/zaqout7/KA-Barbershop/pull/5).

## Phase 5 — Quality assurance and desktop polish

The QA branch adds targeted scheduling, connection, date, and desktop fixes. The [QA report](QA_REPORT.md) records the verification and remaining limitations. The [screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-5/README.md) records the rendered desktop captures.

Phase 5 was merged into `main` in [pull request #6](https://github.com/zaqout7/KA-Barbershop/pull/6).

## Phase 6 — Package and academic delivery

Version 1.0.0 builds a standalone JAR and a Windows ZIP with the original database scripts, launcher, setup guides, and third-party notices. See the [release guide](RELEASE.md) for packaging and the post-merge publication workflow. The [project guide](PROJECT_GUIDE.md), [viva guide](VIVA_GUIDE.md), and [demo guide](DEMO_GUIDE.md) describe the checked-in application and schema.

## v1.0.1 — Local database configuration

The desktop supports optional remembered connection settings and automatic login. On Windows, the saved password is protected with DPAPI. The release includes a sample configuration file. [Database setup](DATABASE_SETUP.md) · [Release guide](RELEASE.md)

## v1.0.2 — Persistent automatic connection

Windows uses `%LOCALAPPDATA%\KA-Barbershop\database.properties` across JAR and compiled-class launches. The first setup enables both remember and startup login. [Database setup](DATABASE_SETUP.md)

## v1.0.3 — Managed local PostgreSQL

The Windows offline package includes Java and PostgreSQL. First launch initializes a dedicated local database with the original SQL. [Installation](INSTALLATION.md)

## v1.0.4 phase 1 — Calendar and availability

Appointments adds a day calendar with weekly navigation and database-backed barber columns. Availability adds date and time spinners and atomic batch creation after a preview.

## v1.0.4 — Service-first scheduling and search

Booking starts with the customer and service. PostgreSQL assignments determine the barber choices, and the scheduling service checks each slot and quote before committing. Search controls support the existing directories, assignment forms and booking selectors. Report search filters the displayed breakdown and keeps the selected period's totals. [Screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/v1.0.4/README.md)

## v1.0.5 — Booking and working hours

Appointments opens on the current calendar day. Booking fills single compatible selections and opens with Onsite selected. Forms use editable Swing selectors for search. Availability supports repeated hours on selected days with a live slot summary. [User guide](USER_GUIDE.md)

## v1.0.6 — Receptionist workflows

Fresh managed databases start with 30 days of barber availability. The Working hours dialog can fill gaps for several barbers at once. Calendar booking keeps the selected barber and date visible as a summary, and the picker fields accept direct typing. [User guide](USER_GUIDE.md)
