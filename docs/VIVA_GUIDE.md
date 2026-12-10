# Viva guide

## Opening explanation

“KA-Barbershop is a Java Swing desktop application connected to native PostgreSQL through JDBC. The seven-table schema models customers, barbers, services, availability, appointments, and reviews. The Java service layer checks scheduling rules in database transactions, and the financial report uses amounts stored when each appointment was booked.”

## Code to have open

| If asked about | Open |
| --- | --- |
| Desktop startup and navigation | [`BarbershopApp.main()`](../src/main/java/com/kabarbershop/BarbershopApp.java) and [`DesktopWindow.navigate()`](../src/main/java/com/kabarbershop/desktop/DesktopWindow.java) |
| A user action and its feedback | [`BookingDialog.booking()`](../src/main/java/com/kabarbershop/desktop/BookingDialog.java) and [`EditDialog`](../src/main/java/com/kabarbershop/desktop/EditDialog.java) |
| Connection and transaction handling | [`Database.write()`](../src/main/java/com/kabarbershop/database/Database.java) and [`JdbcDao`](../src/main/java/com/kabarbershop/database/JdbcDao.java) |
| Conflicts and money snapshots | [`SchedulingService`](../src/main/java/com/kabarbershop/database/SchedulingService.java) and [`AppointmentDao`](../src/main/java/com/kabarbershop/database/AppointmentDao.java) |
| Keys, constraints, and reporting | [Original DDL](../creatingAndAlter.sql) and [`ReportingDao`](../src/main/java/com/kabarbershop/database/ReportingDao.java) |

## Explain CRUD and relationships

For a customer, `CatalogService.createCustomer()` validates form input and calls `CustomerDao` to insert. `CustomerDao` maps query results to `Customer` records for the directory. `CatalogService.updateCustomer()` and `deleteCustomer()` route edits and deletions through the write transaction. PostgreSQL rejects deleting a referenced customer because `appointment.customer_id` is a foreign key with `ON DELETE RESTRICT`. The `customer.customer_id` primary key identifies a single row. The review foreign key instead uses `ON DELETE CASCADE`, so deleting an appointment removes its dependent review. Its unique constraint prevents two reviews for the same appointment.

## Explain SQL from the project

The original schema protects an active slot with a partial unique index.

```sql
CREATE UNIQUE INDEX uq_active_availability_slot
    ON Appointment (Availability_ID)
    WHERE Status IN ('upcoming', 'completed');
```

`ReportingDao.commissionsByBarber()` uses the following projection, joins, and grouping. The application also includes a bound range filter on `av.starttime`. Run this all-time equivalent on the demonstration database.

```sql
SELECT b.barber_id, b.fname || ' ' || b.lname AS barber_name,
       COUNT(*) AS completed, SUM(a.commission_amount) AS commission
FROM appointment a
JOIN availability av ON av.availability_id = a.availability_id
JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
JOIN barber b ON b.barber_id = bs.barber_id
JOIN service s ON s.service_id = bs.service_id
WHERE a.status = 'completed'
GROUP BY b.barber_id
ORDER BY b.lname, b.fname, b.barber_id;
```

`JOIN` follows the foreign keys to the barber on each booking. `GROUP BY` produces one result per barber. `COUNT` counts completed bookings and `SUM` adds the stored commissions. In pgAdmin the seeded totals across all barbers should sum to ILS 49.20. See `ReportingDao.revenueTotals()` for completed sales and net revenue.

## Likely questions

| Question | Answer |
| --- | --- |
| Why use `PreparedStatement`? | Parameters are bound separately from SQL text. They remain data when they contain quotes or other special characters. The DAO also closes the statement and result set automatically. |
| Why have both DAOs and services? | DAOs contain queries and map records. Services check business rules across tables and own the steps that must succeed together. |
| What happens if a slot is taken while someone is booking it? | Writers take the same PostgreSQL advisory transaction lock. The next writer checks the committed bookings under that lock and rejects the conflict. The partial unique index also protects an active availability ID. |
| Why use rollback? | If a booking for a new customer fails after inserting the customer, both writes roll back. The database never keeps a partial result of that operation. |
| Why use `BigDecimal`? | Currency uses exact decimal arithmetic. Quote calculation rounds commission half up to two decimal places, and the appointment stores both numbers for later reporting. |
| Why does a canceled booking remain in history? | It has a terminal status and stays visible. The active-slot index and overlap checks allow its slot to be booked again. |
| Why do dates use shop local time? | The academic schema stores local timestamps. The desktop uses `Asia/Hebron` to decide which slots are current or upcoming. A repeated local time at a daylight-saving change remains ambiguous in this schema. |
| What would you improve with more time? | Large all-time tables could page rows. Direct SQL can bypass service-level overlap and review-eligibility rules. The app serializes writers, and its original integer keys may be reused after deletion of the highest ID. |
