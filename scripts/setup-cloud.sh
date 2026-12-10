#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
tools_dir="$PWD/work/cloud-tools"
debian_root="$tools_dir/debian-root"
export KA_MAVEN_REPO="$tools_dir/maven-repository"
mkdir -p "$tools_dir/downloads" "$KA_MAVEN_REPO"

install_archive() {
    local destination=$1 url=$2 checksum_command=$3 checksum=$4
    local archive="$tools_dir/downloads/${destination##*/}.tar.gz"
    local staging
    if [[ ! -f "$archive" ]]; then
        curl --fail --silent --show-error --location --retry 2 "$url" -o "$archive.part"
        mv "$archive.part" "$archive"
    fi
    printf '%s  %s\n' "$checksum" "$archive" | "$checksum_command" --check --status || {
        printf 'Checksum mismatch for %s\n' "$archive" >&2
        return 1
    }
    staging=$(mktemp -d "$tools_dir/extract.XXXXXX")
    tar -xzf "$archive" --strip-components=1 -C "$staging"
    mv -T "$staging" "$destination"
}

java_21() {
    [[ -n $1 && -x "$1/bin/java" && -x "$1/bin/javac" ]] &&
        "$1/bin/javac" -version 2>&1 | grep -Eq '^javac 21([.]|$)'
}

java_home=${JAVA_HOME:-}
if ! java_21 "$java_home" && command -v javac >/dev/null; then
    java_home=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
fi
if ! java_21 "$java_home"; then
    java_home="$tools_dir/jdk"
    if ! java_21 "$java_home"; then
        case "$(uname -s)-$(uname -m)" in
            Linux-x86_64) ;;
            *) printf 'Install a Java 21 JDK for this platform and set JAVA_HOME.\n' >&2; exit 1 ;;
        esac
        install_archive "$java_home" \
            'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz' \
            sha256sum bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e
    fi
fi
export JAVA_HOME="$java_home"
export PATH="$JAVA_HOME/bin:$PATH"

if ! command -v mvn >/dev/null; then
    if [[ ! -x "$tools_dir/maven/bin/mvn" ]]; then
        install_archive "$tools_dir/maven" \
            'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.12/apache-maven-3.9.12-bin.tar.gz' \
            sha512sum 0a1be79f02466533fc1a80abbef8796e4f737c46c6574ede5658b110899942a94db634477dfd3745501c80aef9aac0d4f841d38574373f7e2d24cce89d694f70
    fi
    export PATH="$tools_dir/maven/bin:$PATH"
fi

select_postgres() {
    local postgres_dir executable
    for postgres_dir in "$debian_root/usr/lib/postgresql/17/bin" /usr/lib/postgresql/*/bin; do
        if [[ -x "$postgres_dir/postgres" && -x "$postgres_dir/initdb" &&
              -x "$postgres_dir/pg_ctl" && -x "$postgres_dir/psql" ]]; then
            export PATH="$postgres_dir:$PATH"
            break
        fi
    done
    for executable in postgres initdb pg_ctl psql createdb; do
        command -v "$executable" >/dev/null || return 1
    done
}

configure_debian_tools() {
    local library_dir
    if [[ -d "$debian_root/usr/bin" ]]; then
        export PATH="$debian_root/usr/bin:$PATH"
    fi
    for library_dir in "$debian_root"/usr/lib/*-linux-gnu; do
        [[ -d "$library_dir" ]] || continue
        export LD_LIBRARY_PATH="$library_dir${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
    done
    if [[ -d "$debian_root/usr/share/fonts" ]]; then
        cat > "$tools_dir/fonts.conf" <<'EOF'
<?xml version="1.0"?>
<!DOCTYPE fontconfig SYSTEM "urn:fontconfig:fonts.dtd">
<fontconfig>
  <include>/etc/fonts/fonts.conf</include>
  <dir prefix="relative">debian-root/usr/share/fonts</dir>
</fontconfig>
EOF
        export FONTCONFIG_FILE="$tools_dir/fonts.conf"
        export XDG_CACHE_HOME="${XDG_CACHE_HOME:-$tools_dir/cache}"
    fi
}

configure_debian_tools
missing_packages=()
select_postgres || missing_packages+=(postgresql-17 postgresql-client-17)
if ! command -v Xvfb >/dev/null || ! command -v xvfb-run >/dev/null; then
    missing_packages+=(xvfb)
fi
command -v xauth >/dev/null || missing_packages+=(xauth)
command -v python3 >/dev/null || missing_packages+=(python3)
if ! command -v fc-list >/dev/null; then
    missing_packages+=(fontconfig fonts-crosextra-carlito)
elif ! fc-list : family | grep -E '^(Segoe UI|Carlito)(,|$)' >/dev/null; then
    missing_packages+=(fonts-crosextra-carlito)
fi

if ((${#missing_packages[@]})); then
    # Use the cloud's Debian base and signed indexes without changing the system package state.
    if ! grep -qx 'VERSION_CODENAME=trixie' /etc/os-release; then
        printf 'Install the missing tools with your package manager: %s\n' "${missing_packages[*]}" >&2
        exit 1
    fi
    apt_dir="$tools_dir/debian-apt"
    mkdir -p "$apt_dir"/{lists,archives}/partial "$apt_dir/empty" "$debian_root"
    cat > "$apt_dir/sources.list" <<'EOF'
deb [signed-by=/usr/share/keyrings/debian-archive-keyring.gpg] https://deb.debian.org/debian trixie main
deb [signed-by=/usr/share/keyrings/debian-archive-keyring.gpg] https://deb.debian.org/debian-security trixie-security main
EOF
    cat > "$apt_dir/apt.conf" <<EOF
Dir::Etc::parts "$apt_dir/empty";
Dir::Etc::sourcelist "$apt_dir/sources.list";
Dir::Etc::sourceparts "$apt_dir/empty";
Dir::State::lists "$apt_dir/lists";
Dir::Cache::archives "$apt_dir/archives";
Dir::Cache::pkgcache "";
Dir::Cache::srcpkgcache "";
Debug::NoLocking "true";
Acquire::Languages "none";
EOF
    APT_CONFIG="$apt_dir/apt.conf" apt-get update
    APT_CONFIG="$apt_dir/apt.conf" apt-get --yes --download-only --no-install-recommends \
        install "${missing_packages[@]}"
    for package in "$apt_dir"/archives/*.deb; do
        dpkg-deb --extract "$package" "$debian_root"
    done
    configure_debian_tools
    select_postgres
fi

maven_options=("-Dmaven.repo.local=$KA_MAVEN_REPO")
if [[ -n ${https_proxy:-${HTTPS_PROXY:-}} ]]; then
    # Maven's resolver reads proxies from settings.xml. Retain the cloud's TLS trust.
    export KA_MAVEN_SETTINGS="$tools_dir/maven-settings.xml"
    python3 - <<'PY'
import os
from pathlib import Path
from urllib.parse import unquote, urlsplit
from xml.etree.ElementTree import Element, SubElement, tostring

url = urlsplit(os.environ.get('https_proxy') or os.environ['HTTPS_PROXY'])
settings = Element('settings')
proxy = SubElement(SubElement(settings, 'proxies'), 'proxy')
non_proxy_hosts = os.environ.get('no_proxy') or os.environ.get('NO_PROXY', '')
hosts = [host.strip() for host in non_proxy_hosts.split(',') if host.strip()]
values = {
    'id': 'cloud-proxy', 'active': 'true', 'protocol': url.scheme,
    'host': url.hostname, 'port': str(url.port or (443 if url.scheme == 'https' else 80)),
    'nonProxyHosts': '|'.join('*' + host if host.startswith('.') else host for host in hosts),
}
if url.username is not None:
    values['username'] = unquote(url.username)
if url.password is not None:
    values['password'] = unquote(url.password)
for key, value in values.items():
    SubElement(proxy, key).text = value
path = Path(os.environ['KA_MAVEN_SETTINGS'])
fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
with os.fdopen(fd, 'wb') as output:
    output.write(tostring(settings, encoding='utf-8', xml_declaration=True))
PY
    maven_options+=(--settings "$KA_MAVEN_SETTINGS")
    if [[ -r /etc/ssl/certs/java/cacerts && ${MAVEN_OPTS:-} != *javax.net.ssl.trustStore=* ]]; then
        export MAVEN_OPTS="${MAVEN_OPTS:+$MAVEN_OPTS }-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
    fi
fi

mvn --batch-mode --no-transfer-progress "${maven_options[@]}" \
    org.apache.maven.plugins:maven-dependency-plugin:3.9.0:build-classpath \
    -DincludeScope=runtime "-Dmdep.outputFile=$tools_dir/runtime-classpath"
export KA_RUNTIME_CLASSPATH
KA_RUNTIME_CLASSPATH=$(<"$tools_dir/runtime-classpath")

if (($#)); then
    if [[ $1 == mvn ]]; then
        shift
        exec mvn "${maven_options[@]}" "$@"
    fi
    exec "$@"
fi

javac -version
mvn --version
postgres --version
psql --version
python3 --version
fc-match -f '%{family}\n' 'Segoe UI,Carlito,Liberation Sans'
