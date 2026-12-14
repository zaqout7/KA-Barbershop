# Run KA-Barbershop from source

This compact academic handoff is derived from the published v1.0.1 release (commit `4778de0c7e387a367172df660b5c4a8631306b90`). All Java sources, test files, Maven configuration, SQL files, draw.io model, academic PDF, configuration template, scripts, and project documentation retain their original contents. Final Phase 5 screenshots are included. Only development-only AI skills, agent instructions, CI workflows, and superseded Phase 3/4 screenshots are omitted. Historical documentation links to those omitted screenshots refer to the [full v1.0.1 release source](https://github.com/zaqout7/KA-Barbershop/tree/v1.0.1). This is a separate submission branch, not a new application version.

## IntelliJ IDEA

1. Extract the complete archive. Open the folder containing `pom.xml` in IntelliJ IDEA as a Maven project.
2. Select JDK 21 as the project SDK. Allow Maven to resolve dependencies (internet access is needed the first time).
3. Open `src/main/java/com/kabarbershop/BarbershopApp.java` and run its `main` method using the green Run button.
4. PostgreSQL must be running. If needed, create a fresh `ka_barbershop` database and run `creatingAndAlter.sql` followed by `insertStatments.sql` exactly once in that database. See [Database setup](docs/DATABASE_SETUP.md).
5. Open Database settings and enter the actual JDBC URL, username, and password. On Windows, select Remember connection and Automatically connect on startup if desired. When running from an IDE, the app stores configuration beside the compiled classes, not beside the Java source. Keep private configuration out of any submission.

## Command line alternative

With JDK 21 and Maven installed, run from this folder:

```sh
mvn clean package
java -jar target/KA-Barbershop.jar
```

The first command rebuilds the program from Java source. It may remove settings stored inside `target` from a prior build. PostgreSQL and the database itself are not bundled. See [Project guide](docs/PROJECT_GUIDE.md), [Viva guide](docs/VIVA_GUIDE.md), and [QA report](docs/QA_REPORT.md).

Do not include your generated `database.properties`, IDE caches, `target/`, or `work/` in the submission. The Word report requested by the instructor is a separate deliverable.
