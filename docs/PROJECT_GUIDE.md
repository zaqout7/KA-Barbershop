# KA-Barbershop project guide

KA-Barbershop manages a shop's schedules, appointments, service pricing, and reviews. Java 21 and Swing provide the desktop UI, PostgreSQL stores the original academic schema, and pgJDBC connects them. Maven builds `target/KA-Barbershop.jar` as a standalone executable.

## Source layout

| Path | Responsibility |
| --- | --- |
| [`BarbershopApp.java`](../src/main/java/com/kabarbershop/BarbershopApp.java) | Starts `DesktopWindow.open()` on the Swing event dispatch thread. |
| [`desktop/`](../src/main/java/com/kabarbershop/desktop/) | The eight `Screen` subclasses, management dialogs, reusable components, and `ShopData`, which wires screens to the database layer. |
| [`model/`](../src/main/java/com/kabarbershop/model/) | Immutable Java records for the seven tables, appointment enums, and `DateRange`. |
| [`database/`](../src/main/java/com/kabarbershop/database/) | `Database`, JDBC helpers, one DAO per table, reporting queries, and the three write services. |
| [`src/test/`](../src/test/) | SQL, PostgreSQL, and Swing verification against disposable data. |
| [`creatingAndAlter.sql`](../creatingAndAlter.sql) and [`insertStatments.sql`](../insertStatments.sql) | Original schema and sample data, corresponding to the [draw.io ERD](../KandA.drawio). |

## Desktop navigation

`DesktopWindow.navigate()` selects a screen using `CardLayout` and starts a refresh. `DesktopWindow.load()` uses a `SwingWorker` so network and database work leave the event dispatch thread responsive. A request sequence keeps a late read result from replacing the selected view. `DataTable` maps sorted view rows back to their model rows for selection and actions. The table controls and screen scopes are described in the [user guide](USER_GUIDE.md).

| Class | Screen and purpose |
| --- | --- |
| `OverviewScreen` | Daily figures and schedule, barber workload, recent appointments, common actions. |
| `AppointmentsScreen` | Search, sort, date and status filters, booking details and status actions. |
| `CustomersScreen` | Customer records and appointment history. |
| `BarbersScreen` | Barber records, service assignments, pricing, and barber schedules. |
| `ServicesScreen` | Service definitions and barber-specific offerings. |
| `AvailabilityScreen` | Working windows and slot occupancy. |
| `ReportsScreen` | Completed revenue and commissions, net revenue, status counts, and breakdowns. |
| `ReviewsScreen` | Customer reviews, eligibility, and average barber ratings. |

## Models, relationships, and DAOs

| PostgreSQL table | Java model / DAO | Relationships |
| --- | --- | --- |
| `customer` | `Customer` / `CustomerDao` | A customer can have many appointments. |
| `barber` | `Barber` / `BarberDao` | A barber has many availability windows and assigned offerings. |
| `service` | `Service` / `ServiceDao` | The service defines the name and duration and can appear in many offerings. |
| `barber_service` | `BarberService` / `BarberServiceDao` | Joins one barber and one service per offering, with price and commission rate. The pair is unique. |
| `availability` | `Availability` / `AvailabilityDao` | Links a barber to a local start and end. An appointment references the window. |
| `appointment` | `Appointment` / `AppointmentDao` | References a customer, barber service, and availability. Stores its own status, channel, and booked price and commission. |
| `review` | `Review` / `ReviewDao` | References an appointment. A unique foreign key limits it to one review per appointment. |

A DAO holds SQL and translates JDBC result sets into records. `JdbcDao.query()` and its companion methods bind inputs with `PreparedStatement` and close statements and results with try-with-resources. `DatabaseSettings` reads environment defaults or receives fields from `SettingsDialog`. `Database` opens and closes a JDBC connection for each operation, keeps verified session overrides in memory, and maps driver failures to user-facing categories.

`CatalogService` manages customer, barber, service, and offering writes. `SchedulingService` handles availability and appointment rules and checks quotes and snapshots under a write lock. `ReviewService` validates that an appointment is completed before saving its review. `ReportingDao` owns read-only aggregate and schedule queries.

## From the booking button to PostgreSQL

1. `AppointmentsScreen` opens `BookingDialog`. The dialog asks `SchedulingService.compatibleSlots()` for eligible windows and displays the price and commission for the selected offering.
2. **Confirm booking** builds the request in `BookingDialog.booking()`. The shared `EditDialog` disables repeat submission. `DesktopWindow.save()` runs the write on a worker.
3. `SchedulingService.book()` or `bookNewCustomer()` calls `Database.write()`. The service reloads the selected slot and offering, checks for overlapping active bookings, verifies duration and quote, and calls `AppointmentDao` to insert the record. A newly entered customer is inserted in the same transaction.
4. `Database.write()` commits and returns, or rolls back if validation or a database operation fails. The UI closes the dialog and refreshes after a successful commit. A failed save leaves the entered values available for correction.

PostgreSQL's transaction-scoped advisory lock serializes app writers before the service checks current rows. `JdbcDao` also locks the target table before allocating the next integer ID. The original partial unique index on `appointment(availability_id)` backs up same-slot protection for upcoming and completed appointments. Adjacent windows can meet at an endpoint because overlap checks treat windows as half-open.

## Reporting and money

`ReportingDao.revenueTotals()` joins appointments to availability for date filtering. `revenueBreakdown()` joins offering, barber, and service and groups the same stored amounts at different levels. Only `completed` appointments contribute revenue. `SchedulingService.quote()` uses `BigDecimal` and rounds the commission to two decimal places. The report uses each appointment's saved amounts, so later pricing changes affect new quotes. Net revenue subtracts the saved commission from the saved price. [Architecture and operational limits](ARCHITECTURE.md)
