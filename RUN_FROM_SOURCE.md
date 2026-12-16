# Run KA-Barbershop v1.0.6 from source

This academic handoff contains the Java source, Maven build, original SQL scripts and EER files, tests, and project documentation. The first Maven build needs access to Maven Central to resolve its dependencies. The application uses the packaged PostgreSQL tools for Windows x64 and Linux x64.

## IntelliJ IDEA

1. Open the folder containing `pom.xml` as a Maven project and select JDK 21.
2. After Maven finishes importing, open `src/main/java/com/kabarbershop/BarbershopApp.java` and run its `main` method.
3. Overview opens after the first-run database setup. Later launches reuse the per-user database.

## Maven and JAR

```sh
mvn clean package
java -jar target/KA-Barbershop.jar
```

The managed database lives in the current user's application data folder, outside Maven's build output. Windows users who want an offline launch with Java included can download the release ZIP. [Installation](docs/INSTALLATION.md) · [Database setup](docs/DATABASE_SETUP.md)

Appointments opens on today’s calendar. Use List to see appointment records. New bookings start with a customer and service. The calendar can also open booking with a barber and availability interval selected. [User guide](docs/USER_GUIDE.md)

Fresh managed databases receive working hours automatically. Use Availability → Working hours to add hours for several barbers. See the [user guide](docs/USER_GUIDE.md) for booking, date pickers, and time entry.
