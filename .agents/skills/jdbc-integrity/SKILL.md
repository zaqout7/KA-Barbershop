---
name: jdbc-integrity
description: Implement or review PostgreSQL and JDBC queries, transactions, booking integrity, and schema changes for KA-Barbershop.
---

# JDBC integrity

- Read [the schema findings](../../../docs/FINDINGS.md) before changing persistence. Preserve the root SQL scripts and ERD artifacts. Put approved database changes in separate migration files.
- Bind parameters with `PreparedStatement` and close JDBC resources with try-with-resources. Read connection settings from the environment. Use `BigDecimal` for ILS and `LocalDateTime` for legacy timestamps interpreted in `Asia/Hebron`.
- Keep related reads and writes in one transaction and roll back on failure. Coordinate concurrent bookings with database constraints or locking, then handle expected SQLSTATEs. Validate the slot's barber and duration against the offering.
- Verify writes and their failure paths in a disposable PostgreSQL database. Treat slot occupancy and business rules as database integrity concerns.
