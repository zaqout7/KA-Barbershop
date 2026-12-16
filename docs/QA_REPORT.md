# Phase 5 QA report

## Scope

Reviewed the 52 application Java classes, the JDBC queries and resource scopes, the three write services, and the eight Swing screens and workflow dialogs. The audit followed data and events from form input through prepared statements and the service transactions to screen refresh. Applied the five repository skills, including UI/UX Pro Max guidance for date entry, focus, and empty states.

SQL input values use prepared-statement parameters. Dynamic table and column identifiers in the DAO helper come from internal constants. The booking writer lock, per-insert table lock, rollback, foreign keys, and stored financial snapshots retain their original behavior. Application errors expose safe categories and messages without printing JDBC exception details or connection settings.

## Confirmed issues and fixes

| Issue | Change and regression |
| --- | --- |
| New booking showed historical slots by default | The chooser uses the current Asia/Hebron shop time as its inclusive lower bound. An explicit checkbox includes historical slots. A fixed-clock Swing test checks current, future, and original historical slots, cancellation, and an actual historical booking. |
| A changed slot or appointment could be acted on from an older form | Desktop confirmations pass the displayed booking snapshot. The service compares it inside the existing transaction before booking, rescheduling, or changing status. The database suite tests a moved slot and stale status and reschedule actions. |
| A delayed startup verification could overwrite a successful connection change | Connection attempts use their own request sequence. A delayed socket test verifies that an earlier failure cannot replace newer authenticated settings. |
| The availability editor discarded seconds | The editor uses a lossless timestamp representation with optional seconds. A Swing save/read-back test checks microseconds. |
| The default connection check accepted databases without the application schema | The check requires all seven table names in the active search path. The settings parser rejects inline JDBC username and password options and error classification keeps valid read sessions connected on permission errors. These paths have regression checks. |
| Date-range error text hid which field was wrong and rejected applying blank fields | Validation identifies the invalid field or reverse order. Blank fields restore all time. Swing tests check those inputs and verify that sorting still opens the selected appointment. |
| Booking preview issued a conflict query for each candidate | A set-based PostgreSQL overlap query returns the preview. Transaction-level conflict validation remains in place. |
| The Overview loaded the full schedule for an eight-row section | A PostgreSQL limit returns the same ordered recent rows. A fixture comparison checks the result against the full schedule. |

Swing refinements include a quieter dropdown focus treatment, restrained row hover, visible daily scope, and a commit-confirmed save message. The compact Overview uses shorter captions and a wider recent-appointment status column. Destructive confirmation, row selection, compact horizontal scrolling, and keyboard focus were exercised using the existing controls.

## Executed checks

| Check | Result |
| --- | --- |
| Maven `clean verify` and packaged desktop smoke test | Passed on Java 21 and Maven 3.9.12. The packaged app launched under Xvfb and authenticated over JDBC using SCRAM. |
| Original schema and database integration | Passed on native PostgreSQL 17.12 with pgJDBC 42.7.15. Verified 7 tables, 29 validated constraints, 13 rejected writes, all-table CRUD, availability and booking conflicts, separate concurrent IDs, rollback, review eligibility, delete restrictions and cascade, historical pricing and commission, and server restart recovery. |
| Independent SQL comparison | Passed. The original seed had 41 records and 8 appointments: 5 completed, 1 upcoming, 1 canceled, and 1 not attended. SQL and application reports returned ILS 113.00 in completed sales, ILS 49.20 in commissions, and ILS 63.80 net. |
| Desktop reads and write workflows | Passed. The suites covered navigation, search, sorting and row details, date and status filters, CRUD, cancels, destructive actions, duplicate data, concurrent conflict, rollback, rescheduling, all terminal states, and persistence in a fresh application process. |
| Targeted regressions | Passed for stale confirmations, delayed connection results, invalid or uninitialized database settings, query order, timestamp precision, blank filters, empty tables, and the controlled-clock booking cutoff. |
| Visual verification | Captured and inspected 32 live screen views and 44 in-context dialog views at 980×620, 1280×720, 1600×900, and 1920×1080. The [screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-5/README.md) contains the screen views and 11 standalone dialog captures. Dense tables use native scrollbars at the smallest size. |
| Repository integrity | All seven original academic files and 52 installed skill files matched the Git baseline byte-for-byte. The upstream skill data validator passed. |

## Measured query performance

The disposable fixture added 3,000 availability windows and 2,000 appointments. Each measurement used a warm-up followed by three timed JDBC calls on the same fixture.

| Query | Original median | Phase 5 median | Phase 5 samples |
| --- | --- | --- | --- |
| Compatible booking slots | 3,414 ms | 181 ms | 174, 181, 187 ms |
| Full schedule | 24 ms | 20 ms | 19, 20, 22 ms |
| Overview's eight recent rows | Full schedule, then sliced in Java | 13 ms | 9, 13, 19 ms |

The regression verifies that the bounded query returns the same ordered rows as slicing the complete schedule. The measurements describe this local fixture and toolchain.

## Reproduction

```sh
scripts/verify-foundation.sh --database
scripts/verify-foundation.sh --quality-data
scripts/verify-foundation.sh --qa
scripts/verify-foundation.sh
```

The runner builds the application with Maven `clean verify` and creates a disposable PostgreSQL cluster from the original academic DDL and seed. The QA mode runs the existing desktop and business workflows, additional regressions, and Xvfb captures. The larger fixture exists only in the disposable database.

## Remaining limits

- Linux/Xvfb was the visual test platform. Windows and its Segoe UI rendering need separate verification.
- Large all-time tables still load their result sets into memory. No pagination or schema change was needed for the measured fixture.
- The academic schema stores a shop wall clock without a time-zone offset. Its timestamps cannot distinguish a repeated local time during a daylight-saving transition.
- Catalog edit forms still use the existing last-write behavior. Booking and appointment actions now reject changed snapshots. Direct SQL can bypass application rules, and legacy integer IDs may be reused after deletion of the largest ID.

## Readiness

Phase 5 is ready for an academic demonstration on the verified Linux toolchain with native PostgreSQL. The seed results, write workflows, and recovery paths passed against disposable databases. Windows visual verification and final packaging remain Phase 6 work.
