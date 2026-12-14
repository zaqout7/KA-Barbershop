#!/usr/bin/env python3
"""Build the standalone JAR and assemble the Windows release payload."""

from hashlib import sha256
import os
from pathlib import Path
from shutil import copyfile, which
from subprocess import run
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


ROOT = Path(__file__).resolve().parent.parent
TARGET = ROOT / 'target'
JAR_NAME = 'KA-Barbershop.jar'
ZIP_NAME = 'KA-Barbershop-Windows.zip'


def build() -> None:
    maven = which('mvn')
    if not maven:
        raise SystemExit('Maven is required to build the distribution. Install Maven or use scripts/setup-cloud.sh.')
    command = [maven, '--batch-mode', '--no-transfer-progress']
    if repository := os.environ.get('KA_MAVEN_REPO'):
        command.append(f'-Dmaven.repo.local={repository}')
    if settings := os.environ.get('KA_MAVEN_SETTINGS'):
        command.extend(['--settings', settings])
    run([*command, 'clean', 'verify'], cwd=ROOT, check=True)


def package() -> None:
    release = TARGET / 'release'
    release.mkdir()
    jar = release / JAR_NAME
    copyfile(TARGET / JAR_NAME, jar)

    with ZipFile(jar) as standalone:
        manifest = standalone.read('META-INF/MANIFEST.MF')
        if (b'Main-Class: com.kabarbershop.BarbershopApp' not in manifest
                or b'Multi-Release: true' not in manifest or b'Class-Path:' in manifest):
            raise SystemExit('The standalone JAR has an unexpected manifest.')
        driver_service = standalone.read('META-INF/services/java.sql.Driver')
        if b'org.postgresql.Driver' not in driver_service:
            raise SystemExit('The pgJDBC service registration is missing.')
        standalone.getinfo('org/postgresql/Driver.class')
        for resource in ('postgres-windows-x86_64.txz', 'postgres-linux-x86_64.txz'):
            standalone.getinfo(resource)

    dependency_licenses = {f'licenses/{file.name}': file.read_bytes()
                           for file in (ROOT / 'distribution' / 'licenses').iterdir()}

    runtime = TARGET / 'windows-java'
    if os.name == 'nt':
        run(['jlink', '--add-modules', 'java.se,jdk.crypto.ec,jdk.charsets,jdk.localedata,jdk.unsupported',
             '--strip-debug', '--no-header-files', '--no-man-pages', '--output', str(runtime)], check=True)
        # App-local Visual C++ redistributable files supplied by Visual Studio.
        redist = []
        for env in ('ProgramFiles', 'ProgramFiles(x86)'):
            redist.extend(Path(os.environ[env]).glob('Microsoft Visual Studio/*/*/VC/Redist/MSVC/*/x64/Microsoft.VC14*.CRT'))
        if not redist:
            raise SystemExit('The Windows build needs the Visual Studio x64 redistributable files.')
        for dll in max(redist, key=lambda path: tuple(map(int, path.parents[1].name.split('.')))).glob('*.dll'):
            if not (runtime / 'bin' / dll.name).exists():
                copyfile(dll, runtime / 'bin' / dll.name)
        for name in ('java.exe', 'msvcp140.dll', 'vcruntime140.dll'):
            if not (runtime / 'bin' / name).is_file():
                raise SystemExit(f'Missing offline Windows runtime file: {name}')

    launcher = (ROOT / 'distribution' / 'START.bat').read_bytes().replace(b'\r\n', b'\n')
    files = {
        JAR_NAME: jar.read_bytes(),
        'START.bat': launcher.replace(b'\n', b'\r\n'),
        'creatingAndAlter.sql': (ROOT / 'creatingAndAlter.sql').read_bytes(),
        'insertStatments.sql': (ROOT / 'insertStatments.sql').read_bytes(),
        'database.properties.example': (ROOT / 'database.properties.example').read_bytes(),
        **{
            name: (ROOT / 'docs' / name).read_bytes()
            for name in ['INSTALLATION.md', 'DATABASE_SETUP.md', 'USER_GUIDE.md', 'THIRD_PARTY_NOTICES.md']
        },
        **dependency_licenses,
    }
    if os.name == 'nt':
        files.update({f'java/{path.relative_to(runtime).as_posix()}': path.read_bytes()
                      for path in runtime.rglob('*') if path.is_file()})
    windows_zip = release / ZIP_NAME
    with ZipFile(windows_zip, 'w') as archive:
        for filename, contents in sorted(files.items()):
            entry = ZipInfo(filename, date_time=(1980, 1, 1, 0, 0, 0))
            entry.create_system = 3
            entry.external_attr = 0o100644 << 16
            archive.writestr(entry, contents, compress_type=ZIP_DEFLATED, compresslevel=9)

    with ZipFile(windows_zip) as archive:
        if archive.namelist() != sorted(files) or archive.testzip() is not None:
            raise SystemExit('Windows ZIP integrity check failed.')
        for name, contents in files.items():
            if archive.read(name) != contents:
                raise SystemExit(f'Windows ZIP content mismatch: {name}')

    checksums = ''.join(f'{sha256(path.read_bytes()).hexdigest()}  {path.name}\n' for path in [jar, windows_zip])
    (release / 'SHA256SUMS.txt').write_bytes(checksums.encode('ascii'))
    print(checksums, end='')


if __name__ == '__main__':
    build()
    package()
