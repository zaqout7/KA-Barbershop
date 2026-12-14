# Windows installation

KA-Barbershop 1.0.2 is a native desktop application. The Windows ZIP includes the application and its JDBC driver. Install Java and PostgreSQL separately. The app runs without Maven, an IDE, or Python.

## 1. Install the prerequisites

1. In **Settings → System → About**, check whether your PC is x64 or ARM64.
2. Download the matching **Java 21 JDK** Windows installer. In the installer, enable **Add to PATH** or **Set JAVA_HOME**. Open a new Command Prompt and run `java -version`. The first line should report version 21. The launcher also accepts newer Java runtimes. [Eclipse Temurin downloads](https://adoptium.net/temurin/releases/?version=21)
3. Install PostgreSQL for Windows and include **pgAdmin 4**. Keep the server port and administrator password you choose during setup. Port `5432` is the default. If the university provides a PostgreSQL server, get its hostname, port, and database account from the administrator. [PostgreSQL for Windows](https://www.postgresql.org/download/windows/)

## 2. Extract and prepare

1. Download `KA-Barbershop-Windows.zip` from the GitHub release. If you have `SHA256SUMS.txt`, run `Get-FileHash .\KA-Barbershop-Windows.zip -Algorithm SHA256` in PowerShell from your Downloads directory and compare the result with the ZIP entry in that file.
2. In File Explorer, right-click the ZIP and choose **Extract All**. A folder such as `Documents\KA Barbershop` works. Leave `START.bat` and `KA-Barbershop.jar` in the same extracted folder. You can open the `.md` guides in Notepad.
3. Use pgAdmin to prepare a dedicated database and load the included SQL files in order. [Database setup](DATABASE_SETUP.md)

## 3. Start and connect

1. Double-click `START.bat`. Leave its command window open while using the app.
2. In the app, select **Database settings** at the bottom of the sidebar. Enter your JDBC URL, database username, and password, then select **Connect**. A local example URL is `jdbc:postgresql://localhost:5432/ka_barbershop`.
3. On initial setup, **Remember connection** and **Automatically connect on startup** are already selected. After a successful login, the app opens Overview and reuses your per-user settings on subsequent launches. [User guide](USER_GUIDE.md)
4. Close the application window to exit. Reopen `START.bat` for the next session.

## If startup fails

| Message or symptom | What to check |
| --- | --- |
| Java was not found or is incompatible | Run `java -version` in a new Command Prompt. Install Java 21 and set `JAVA_HOME` through the Java installer if an older Java remains on `PATH`. |
| JAR is missing | Extract the entire ZIP and start the launcher from the extracted folder. |
| Startup diagnostics | Copy the log path displayed by the launcher and open it in Notepad. It is stored in your Windows temporary folder. |
| The app opens disconnected | Check the PostgreSQL service, JDBC URL, username, and password. The server-side steps and common error messages are in [Database setup](DATABASE_SETUP.md). |

For a manual launch, open Command Prompt in the extracted folder and run `java -jar KA-Barbershop.jar`.
