# Run KA-Barbershop from source

Compact academic handoff of v1.0.2 (commit `622806d5c1c1c5df24648f05f0aee9117e657331`). All retained files from the release are byte-for-byte identical. Java source, tests, Maven build, SQL, draw.io model, academic PDF, configuration template, scripts, documentation and final screenshots are preserved. Only AI development skills, agent instructions, CI workflows and superseded Phase 3/4 screenshots are omitted. Historical links to omitted files can be viewed in the [full release source](https://github.com/zaqout7/KA-Barbershop/tree/v1.0.2).

## IntelliJ IDEA

1. Extract the archive and open the directory containing `pom.xml` as a Maven project.
2. Select JDK 21 as project SDK and allow Maven to resolve dependencies (internet access is needed on first import).
3. Open `src/main/java/com/kabarbershop/BarbershopApp.java` and run its main method.
4. Ensure PostgreSQL is running. If the project database is not initialized, create a fresh `ka_barbershop` database and run `creatingAndAlter.sql` followed by `insertStatments.sql` once. See [Database setup](docs/DATABASE_SETUP.md).
5. Open Database settings if necessary. Enter the actual JDBC URL, username and password, select Remember connection and Automatically connect on startup, and connect. On Windows the profile is shared across IDE and JAR launches in `%LOCALAPPDATA%/KA-Barbershop/database.properties`, with the password protected by Windows DPAPI. It survives rebuilds and project moves on the same Windows account. Existing v1.0.1 settings can migrate when found at the original application code location. If a previous profile is in another folder, enter the connection once again. Do not distribute the private configuration.

## Command line alternative

With JDK 21 and Maven installed, from the project root:

```sh
mvn clean package
java -jar target/KA-Barbershop.jar
```

PostgreSQL remains a separate prerequisite. See [Project guide](docs/PROJECT_GUIDE.md), [Viva guide](docs/VIVA_GUIDE.md), and [QA report](docs/QA_REPORT.md).

Exclude `target/`, `work/`, IDE caches and any private database configuration from submission. Submit the Word report separately.
