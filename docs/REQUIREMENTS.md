# Requirements

KA-Barbershop is an English-language desktop application for managing a barbershop. The project uses a full Java 21 JDK, Maven, Swing and AWT, JDBC, and PostgreSQL. Application interfaces are native Swing components. UI/UX Pro Max is an agent reference and has no application runtime role.

## Shop defaults

- Currency is Israeli new shekel (`ILS`). Store and calculate currency as decimal values.
- Shop time zone is `Asia/Hebron`. Interpret timestamps from the original database as local shop time.
- All interface labels and messages are in English.

## Domain scope

The academic model stores customers, barbers, services, barber-specific offerings, availability, appointments, and reviews. Future business workflows will use those entities and preserve historical booking prices and commissions. Database constraints and application validation will work together to protect booking integrity.

## Phase 1 acceptance

Phase 1 delivers the repository skills, reproducible toolchain setup, Maven project layout, a launchable settings window, and written architecture and findings. Verification must compile Java 21, load the original SQL into disposable native PostgreSQL, exercise JDBC and constraints, and render Swing under Xvfb. GitHub publication requires a matching remote branch SHA and a pull request against `main`.

## Version 1.0.0 delivery

Distribute a standalone Java 21 Swing JAR and a Windows ZIP with the launcher, original SQL, installation and database instructions, user guide, and dependency notices. Java and PostgreSQL are installed separately. The release assets include SHA-256 hashes. The academic handoff includes the project, viva, and demo guides.
