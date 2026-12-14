# Architecture

## Application shape

The application is a single Maven module. `BarbershopApp` starts Swing on the event dispatch thread. `DesktopWindow` owns the sidebar and CardLayout that switches between the eight screens. Shared table, control, dialog, and theme classes live in `com.kabarbershop.desktop`. The database API lives in `com.kabarbershop.database`, with immutable records and enums in `com.kabarbershop.model`.

`CatalogService` writes customers, barbers, services, and offerings. `SchedulingService` writes slots and appointments. `ReviewService` handles review eligibility and writes. The seven table DAOs expose reads and implement package-private writes used by those services. `ReportingDao` reads schedules, workload, customer history, status counts, completed financial totals, commissions, and ratings. Phase 3 screens use these read APIs from `SwingWorker`. UI updates occur on the event dispatch thread and obsolete responses are ignored after navigation or a connection change.

## Connections and transactions

`Database` opens and closes a JDBC connection for each operation. A default instance reads `KA_DB_URL`, `KA_DB_USER`, and `KA_DB_PASSWORD`. Call `connectForSession(DatabaseSettings)` to verify alternative settings and keep them in memory until `clearSessionSettings()` or application exit. `verify()` checks connectivity. After a disconnect, the next operation can connect once PostgreSQL is available. The API returns safe error messages and SQLSTATE categories. Interrupted writes require checking the stored result before retrying.

Writes use one `READ COMMITTED` transaction. The transaction takes a PostgreSQL advisory lock before any validation reads, so concurrent application writers see the preceding commit before making their own decision. Inserts also lock the target table in `SHARE ROW EXCLUSIVE` mode before choosing the next integer ID. SQL parameters use `PreparedStatement`, resources are closed with try-with-resources, and write failures roll back. The original foreign keys still decide whether deletions are restricted or cascaded.

## Scheduling and reporting

An appointment occupies its full availability window. Slot start is inclusive and end is exclusive, so adjacent slots can be booked independently. `upcoming` and `completed` appointments reserve time. Upcoming appointments can become completed, canceled, or not attended. A reschedule moves an upcoming booking to a compatible slot and preserves its offering and financial snapshot. Availability linked to any appointment keeps its original times.

Appointment price and commission are stored as `BigDecimal` snapshots. Commission uses the offering rate and rounds half up to two decimal places. Reporting uses stored charges and counts only completed appointments as realized revenue. Date ranges operate on the slot's `LocalDateTime` start in the shop's `Asia/Hebron` wall clock, with an exclusive end date. Reports group by the linked catalog records and display their current names.

The booking dialog loads customer, offering, and time-slot choices on workers. The scheduling service previews slots using the same time-window and conflict rules used at commit. Writes recheck the selected slot and quoted charges under the existing writer lock. A new customer and their appointment share one transaction. Appointment changes and other writes use the existing service APIs. After a successful commit the active screen reloads, and opening another screen reads its current data.

Run `scripts/verify-foundation.sh --database` for Maven `clean verify` and the Phase 2 integration suite. The runner creates a disposable PostgreSQL cluster, loads the original schema and seed with `psql`, exercises the JDBC APIs and server recovery, and removes the cluster at exit.

## Desktop launch

Run `mvn clean verify`, then `java -jar target/KA-Barbershop.jar` on a machine with an active display. The standalone JAR includes pgJDBC, its Java service registration, and the license files. The Windows launcher and packaging steps are described in the [release guide](RELEASE.md). In the cloud workspace, prefix these commands with `scripts/setup-cloud.sh` to use the verified toolchain. The desktop can start disconnected and connect through the settings dialog, an opted-in local profile, or the database environment variables.

Run `scripts/verify-foundation.sh --desktop` to build, start native PostgreSQL with the original seed, launch the desktop under Xvfb, and exercise the read workflows. The runner writes real window captures under `target/desktop-screenshots/`.

Run `scripts/verify-foundation.sh --business` to extend that run with management workflows, actual committed writes, and a separate application process that reads the same database. Both modes use a disposable cluster.

The Phase 5 booking preview queries compatible slots as a set, with an optional lower bound supplied by the desktop. The existing writer lock still protects the final validation. Booking and appointment dialogs submit the displayed slot or appointment snapshot for comparison inside that transaction. The recent schedule uses a database-side row limit. Connection verification checks the seven expected table names, and a request sequence protects the session state from delayed verification responses.

## Local database preferences

`LocalDatabaseConfig` stores `database.properties` in the user's application data directory. The code source is used only to locate legacy configurations. It uses Java `Properties` and replaces local configuration after a verified connection. A remembered password is protected by Windows DPAPI for the signed-in user. `WindowsDpapi` exchanges password data over process pipes with Windows PowerShell. On other systems, the profile stores the URL, username, and startup option. Authentication can use a session password or `KA_DB_PASSWORD`.

The desktop performs file, credential, and connection work on background workers. A connection request must still be current before its verified settings become the active session. A failed startup leaves database settings accessible for recovery. [Setup and troubleshooting](DATABASE_SETUP.md)


## Managed local database

`ManagedPostgres` owns a separate PostgreSQL 17 cluster in the user's application data directory. `PostgresRuntime` checks the packaged archive digest and installs the tools on first use. Windows x64 and Linux x64 use the pinned packaged tools. Other architectures can locate PostgreSQL 17 executables on PATH.

The cluster initialization process uses SCRAM and starts the server on loopback with an available port. The app checks the server's data directory over JDBC before applying any schema changes. One transaction applies the original scripts and records completion. A per-user process lock coordinates startup and shutdown. The GUI calls the database worker asynchronously and opens Overview after connecting.
