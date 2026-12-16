# Windows installation

KA-Barbershop v1.0.6 runs on Windows x64. The offline ZIP includes the application, Java 21, and PostgreSQL 17.

1. Download `KA-Barbershop-Windows.zip` and choose **Extract All**.
2. Open the extracted folder and double-click `START.bat`.
3. On the first launch, wait for the app to prepare its local database. Overview opens when PostgreSQL is ready. On later launches, the app opens the same database and shows your saved work.

The application stores its database under `%LOCALAPPDATA%\KA-Barbershop\managed-postgres`. Use the same Windows account when you launch from the JAR, IntelliJ, or Maven. When PostgreSQL comes from a previously saved connection, the app continues to use that profile.

| If you see | Action |
| --- | --- |
| Checking the PostgreSQL connection | Wait for the first launch to complete. |
| Database disconnected | Read the message and select **Retry**. |
| Another window is using the local database | Close the other KA-Barbershop window and select **Retry**. |
| The launcher reports missing files | Extract the full Windows ZIP to a local folder and run `START.bat`. |

[Database details](DATABASE_SETUP.md) · [Using the workspace](USER_GUIDE.md)
