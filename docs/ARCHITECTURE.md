# Architecture

## Application shape

The application is a single Maven module. `BarbershopApp` starts Swing on the event dispatch thread and renders the Phase 1 window. The source layout uses `src/main/java` for the application, `src/test/java` for smoke code, and `src/test/resources` for verification SQL. The foundation window displays shop defaults and starts independently of PostgreSQL.

As workflows are added, keep Swing views responsible for display and input, small service classes responsible for business rules and transaction boundaries, and plain JDBC repositories responsible for SQL and mapping. Introduce a class or package when a workflow needs it. Run JDBC work off the event dispatch thread. Use `PreparedStatement`, try-with-resources, and explicit transactions when a use case performs multiple dependent operations.

## Database

The Phase 1 database is a native PostgreSQL cluster created for each verification run. The original `creatingAndAlter.sql` defines the schema and `insertStatments.sql` seeds it. The verification script starts the database on loopback, runs the scripts with `psql`, checks PostgreSQL constraints, and connects through pgJDBC. The test cluster, transient credentials, and its data are removed afterward.

Future application connections should use environment-supplied settings. Preserve `BigDecimal` for money. Use `LocalDateTime` for the original `TIMESTAMP` columns, interpreted using `Asia/Hebron` at the application boundary. Add approved schema changes in versioned migrations outside the academic files.
