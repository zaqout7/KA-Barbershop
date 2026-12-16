# KA-Barbershop v1.0.6 release

## Build and verify

Run `python3 scripts/package-release.py` from the source checkout with Java 21 and Maven available. In the cloud workspace, use `scripts/setup-cloud.sh python3 scripts/package-release.py`. The script runs Maven `clean verify`, checks the executable JAR metadata, and writes the three assets under `target/release/`.

| Asset | Contents |
| --- | --- |
| `KA-Barbershop.jar` | Executable Swing application, pgJDBC, its qualifier dependency, and their embedded licenses. |
| `KA-Barbershop-Windows.zip` | The same JAR, Java 21 and app-local runtime libraries, `START.bat`, `database.properties.example`, the original SQL files, reader guides, and third-party licenses and notices. |
| `SHA256SUMS.txt` | SHA-256 hashes for the JAR and ZIP. |

Run `sha256sum -c SHA256SUMS.txt` in the asset directory on Linux. On Windows, use `Get-FileHash -Algorithm SHA256` on each file and compare with the corresponding entry. The packaging script fixes the archive timestamps and ordering. Repeat-build hashes are expected to match on the same toolchain and input files.

The native regression commands are below. Each provisions its own disposable PostgreSQL database from the original SQL.

```sh
scripts/verify-foundation.sh --database
scripts/verify-foundation.sh --desktop
scripts/verify-foundation.sh --business
scripts/verify-foundation.sh --quality-data
scripts/verify-foundation.sh --qa
scripts/verify-foundation.sh --calendar
scripts/verify-foundation.sh --usability
scripts/verify-foundation.sh --managed
scripts/verify-foundation.sh --local-config
scripts/verify-foundation.sh
```

The Windows launcher has a quick diagnostic mode. From Command Prompt in the extracted folder, run `START.bat --check-java` to verify runtime discovery without starting Swing. Run `./scripts/test-windows-launcher.ps1 -Zip target/release/KA-Barbershop-Windows.zip` from PowerShell to test the launcher on Windows. The CI smoke job checks discovery, the missing-Java message, and window startup. Visual layout at Windows DPI settings and PostgreSQL installation on Windows require a separate hands-on run.

## Publish the release

Once the v1.0.6 PR is merged, use **Actions → Publish KA-Barbershop v1.0.6 → Run workflow** on `main`. Start the run from the intended merged release revision. The workflow checks out the selected `main` commit, builds the two runnable packages, archives the academic source, verifies the checksums, and publishes `v1.0.6` for that exact SHA. It stops if the version tag already points elsewhere. Build steps only need read access. The publish job has write access to create the release and upload its assets.

Verify that the release appears under **Releases**, that the tag SHA is the merged release SHA, and that all four files are downloadable from the release. Check their SHA-256 hashes after downloading. [Windows installation](INSTALLATION.md) · [Database setup](DATABASE_SETUP.md) · [Project guide](PROJECT_GUIDE.md) · [Viva guide](VIVA_GUIDE.md) · [Demo guide](DEMO_GUIDE.md)

The compact academic ZIP is archived from the verified `submission/clean-v1.0.6` branch. The Windows release workflow builds the offline distribution on an x64 Windows runner.
