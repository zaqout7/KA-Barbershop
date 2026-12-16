# Database findings

## Original files

Baseline `main` was `05de0c7a378c26f1495ab66e61890cf6b3c0a9ff`, the Phase 0 merge. The original seven paths are `.gitattributes`, `.gitignore`, `README.md`, `creatingAndAlter.sql`, `insertStatments.sql`, `KandA.drawio`, and `TWO IMAGES.pdf`. The draw.io file shows the seven entities and their relationships. The PDF contains pgAdmin screenshots of the constraints and ERD. The original DDL defines the executable schema.

## Schema and seed

| Table | Role and key rules | Seed rows |
| --- | --- | ---: |
| `customer` | Customer identity and unique phone | 5 |
| `barber` | Barber identity and unique phone | 5 |
| `service` | Unique service name and positive duration | 5 |
| `barber_service` | Unique barber/service pair, positive price, commission rate in 0–100 | 6 |
| `availability` | Barber's time window, ordered endpoints, unique exact window per barber | 7 |
| `appointment` | Customer, offering, slot, status, channel, price, and commission snapshot | 8 |
| `review` | At most one review per appointment, rating in 0–10 | 5 |

The partial unique index on `appointment(availability_id)` applies to `upcoming` and `completed` rows. The seeds exercise slot reuse with a canceled booking and an upcoming booking on the same slot. Appointment links restrict deletion of referenced customers, offerings, and slots. Deleting an appointment cascades to its review. Barber and service deletion can cascade to dependent rows, subject to the appointment restrictions.

## Integrity gaps to carry forward

- Offerings and availability independently reference a barber. The schema accepts an appointment whose offering and slot belong to different barbers. It also accepts bookings whose available window is shorter than the service duration.
- Exact-slot uniqueness permits partially overlapping windows for a barber. The active-booking index prevents reuse by slot ID and leaves overlapping slots and customer bookings outside its scope. A future booking transaction needs concurrency-safe enforcement for the agreed scheduling rules.
- Appointment commission must be nonnegative and can exceed the appointment price. The schema does not enforce the relationship to the offering rate, and PostgreSQL `numeric` can represent `NaN`. Keep monetary validation and snapshot rounding explicit.
- Reviews can be added to appointments in any status. The DDL constrains valid status values and leaves transitions and review eligibility to future business rules.
- `INT` keys have no generated defaults. Future writers need an explicit ID allocation strategy that works concurrently. Phone and service-name uniqueness uses stored values, so normalization policy also needs a decision.
- `TIMESTAMP` stores wall-clock values without a time zone. The application should attach `Asia/Hebron` explicitly when converting to instants and decide how to handle ambiguous or missing local times around offset transitions.

## Phase 2 enforcement and limits

- The services serialize application writes using a transaction-scoped advisory lock. Booking and availability checks use half-open intervals. The tests exercised competing writers on independent JDBC connections for the same slot, overlapping slots for one barber, and the same customer across two barbers. Serializing writes is suitable for the expected desktop workload and limits concurrent write throughput.
- Direct SQL that omits the advisory lock can bypass overlap, barber identity, service duration, review eligibility, status transition, and financial snapshot rules. Existing legacy data can still contain these inconsistencies. The original partial unique index, foreign keys, and other declared constraints continue to apply to every writer.
- IDs are allocated under a table write lock from the current maximum. This preserves the original schema and prevents duplicate allocation during concurrent inserts. Deleting the highest ID may allow its reuse, so the ID is unsuitable as a permanent external reference after deletion.
- Rescheduling changes the current slot without keeping a separate reschedule log. Terminal appointments remain in the current slot, and deleting them deliberately follows the original review cascade. Availability edits cannot move stored appointment history.
- Reports use slot start as the business date. Shop time is stored as local wall-clock values, so the original schema has no offset or daylight-saving disambiguation. Financial reports aggregate booked snapshots and use current catalog names for display.

## Phase 6 packaging

- The standalone JAR preserves `META-INF/services/java.sql.Driver` for JDBC auto-discovery, pgJDBC's multi-release entries, and both dependency licenses. The ZIP also includes both upstream license texts. The Maven Shade plugin writes the one executable manifest for the combined archive.
- The launcher resolves its files from its own directory and checks Java 21 or later. Database settings are still entered through the app or read from its environment. The distribution leaves Java and PostgreSQL installation to the operator.

## Local credential storage

- The current properties file lives in the per-user KA-Barbershop folder. The app checks the older JAR or compiled-class location during migration. Windows DPAPI binds its encrypted password to the user's Windows profile. On Linux and macOS, the app writes only the URL, username, and startup preference.
- A private profile and its temporary replacement files are ignored by Git. Release packaging explicitly lists the example template and leaves private profiles out.

## Calendar intervals

The calendar selects rows that intersect one shop day, including windows that start before midnight. It clips their presentation to the visible date and gives scheduling operations the original timestamps. Upcoming and completed appointments occupy the full linked slot. Canceled and not-attended appointments remain in the list and release their slots. Barber and availability deletion check appointment history within the existing write transaction.

## Booking selection and report filtering

The desktop loads assignments by service and obtains compatible slots through the scheduling service. The booking transaction compares the assignment identity, slot snapshot, and accepted quote under the database write lock. A removed and recreated assignment can reuse an ID under the original academic schema, so the transaction also checks the barber and service IDs. The report breakdown uses a display filter over the grouped results. Date-range aggregates remain independent of that filter.

## Multi-day working hours

The availability editor generates individual windows for the selected date range and weekdays in Asia/Hebron wall time. An end time earlier than the start crosses midnight. The unused remainder stays free. The existing database transaction rejects overlaps anywhere in the batch and rolls back windows inserted on prior days. The 500-slot limit applies to the whole batch.

## Default schedules and longer reservations

Managed PostgreSQL creates default hours in the same transaction as the private bootstrap marker and the original schema and seed. A restart or upgrade skips the bootstrap write. New-barber schedule creation uses the same transaction as saving the barber. Neither path extends schedules after 30 days. Bulk working hours lock availability, preserve existing records, and insert only the free gaps in bounded JDBC batches with one commit.

A former 30-minute grid could strand a 45-minute service between adjacent free slots. Booking can now join adjacent slots with no appointment history, reserve the shown exact duration, and return the final unused time to availability. The existing write transaction and advisory lock cover the snapshot, assignment, price, conflict and history checks. A previously referenced window can still be booked whole when the existing status rules allow it.
