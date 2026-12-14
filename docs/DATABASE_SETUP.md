# PostgreSQL setup with pgAdmin 4

Version 1.0.3 creates its local PostgreSQL database automatically on the first launch. The offline Windows ZIP includes the required runtime. The app listens on IPv4 loopback, chooses an available port, and uses SCRAM with an internally generated password. On Windows, DPAPI protects the stored password for the signed-in user.

The application data folder is `%LOCALAPPDATA%\KA-Barbershop\managed-postgres` on Windows and `$XDG_CONFIG_HOME/KA-Barbershop/managed-postgres` or `~/.config/KA-Barbershop/managed-postgres` on Linux. The original DDL and seed are applied in one transaction. Keep this folder when moving or rebuilding the project.

Existing saved or environment connections take precedence to keep previously entered data accessible. Press **Ctrl+,** to open advanced database settings for an external connection. The following manual steps apply to external PostgreSQL deployments and academic inspection. The managed local installation starts without them.


Initialize a new, empty database for KA-Barbershop. The setup scripts create the original schema and insert the academic sample records. Choose a fresh database name for each demonstration so the original sample database stays intact.

## 1. Create a login and a database

1. Open **pgAdmin 4**. In the left browser tree, expand **Servers** and select your PostgreSQL server. For a new local installation, use the server administrator account, typically `postgres`, and the password you chose during installation.
2. Under the server, right-click **Login/Group Roles → Create → Login/Group Role**. Set the name to `ka_app`. In **Definition**, enter a unique password you choose. In **Privileges**, enable **Can login?**. Leave superuser and database creation disabled, then save.
3. Right-click **Databases → Create → Database**. Enter `ka_barbershop` as the name and select `ka_app` as the owner. Save.
4. Load the scripts through a connection signed in as `ka_app` so the app account owns the new tables. In pgAdmin, right-click **Servers → Register → Server**. Give the connection a friendly name. In **Connection**, set the host to `localhost` (or your actual server), port to `5432` (or your actual port), **Maintenance database** to `ka_barbershop`, username to `ka_app`, and enter your chosen password. Save the server registration. The pgAdmin master password, when prompted, is separate from your database password.

## 2. Load the original files in order

1. Under the new registration, expand **Databases**. Right-click `ka_barbershop` and choose **Query Tool**. Check the Query Tool is connected to `ka_barbershop` as `ka_app`.
2. Use **Open File** in the Query Tool toolbar to open `creatingAndAlter.sql` from the extracted ZIP. With no text selected, choose **Execute script** or press **F5**. Check **Messages** for successful completion before proceeding.
3. Open `insertStatments.sql` in the same way and execute it second. Check **Messages** again. Run each script once on the fresh database. If setup was interrupted, use a new demonstration database rather than re-running scripts against existing data.
4. Refresh **Schemas → public → Tables**. Check for `appointment`, `availability`, `barber`, `barber_service`, `customer`, `review`, and `service`. A quick check in a new query tab is below.

```sql
SELECT tablename FROM pg_catalog.pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

SELECT status, COUNT(*) AS appointments
FROM appointment
GROUP BY status
ORDER BY status;
```

A fresh copy has eight appointments: five completed and one each upcoming, canceled, and not attended.

## 3. Connect the application

Open **Database settings** in the sidebar and fill the three visible fields.

| Field | Example or source |
| --- | --- |
| PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/ka_barbershop` |
| Username | `ka_app` |
| Password | The login password you set in pgAdmin |

Select **Connect**. A remote PostgreSQL server may require a different host, port, or SSL parameters. Keep credentials in the separate fields. Administrators can also set `KA_DB_URL`, `KA_DB_USER`, and `KA_DB_PASSWORD` for the application process and choose **Use environment**. Keep these values out of scripts and shared files.

### Remember a connection

Select **Remember connection** to save the URL and username in `database.properties` in `%LOCALAPPDATA%\KA-Barbershop\` on Windows after a successful login. Select **Automatically connect on startup** as well to use that connection the next time the app opens. On Windows, the app encrypts the password using Windows Data Protection (DPAPI) for the current Windows user. Both options are selected on initial setup. The app needs write access to your user configuration folder and access to Windows PowerShell for password protection. If you move to another Windows user or computer, enter the password again.

Without a settings file, the form starts with `jdbc:postgresql://127.0.0.1:5432/ka_barbershop` and username `postgres`. Use `ka_app` instead if you created it above. To preconfigure an installation, copy `database.properties.example` to `database.properties` in your user configuration folder and edit the URL and username. Leave the password out of both files. On Linux and macOS the app remembers the URL and username. Supply a password for startup through `KA_DB_PASSWORD` or enter it for the session. A complete `KA_DB_URL` and `KA_DB_USER` environment connection takes precedence at startup. A password-only environment setting can be used with an automatic local profile.

To forget a connection, clear **Remember connection** and connect successfully, which removes the saved endpoint and credentials. The profile keeps the opt-out flags to prevent an old installation from reimporting forgotten credentials. Keep the local file out of shared archives and source control.

| Connection symptom | What to check |
| --- | --- |
| Cannot reach PostgreSQL | Check that the Windows PostgreSQL service is running, the port matches pgAdmin, and the remote server is reachable when applicable. |
| Authentication failed | Use the database login and password, and verify the same account can connect in pgAdmin. |
| Expected schema missing | Check the database name in the URL and confirm all seven tables exist in `public` on that connection. |
| Permission denied | Check that the app user owns the tables or has the required privileges. This setup creates the tables while connected as the app user. |
| Connection lost while saving | Restore the server, then refresh or reconnect. Check whether the record was saved before retrying the change. |

Version 1.0.2 imports a v1.0.1 profile on first use from beside the running JAR or compiled classes, including the adjacent Maven output location. Launch once before cleaning old build output. If you already moved installations, copy the old profile into the per-user folder. Linux and macOS use `$XDG_CONFIG_HOME/KA-Barbershop` or `~/.config/KA-Barbershop`. Existing explicit startup opt-outs are respected. A failed connection leaves **Retry** and **Database settings** available on Overview.
