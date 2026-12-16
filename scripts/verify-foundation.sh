#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
if (($# > 1)) || [[ ${1:-} != '' && $1 != --database && $1 != --desktop && $1 != --business && $1 != --quality-data && $1 != --qa && $1 != --local-config && $1 != --managed && $1 != --calendar && $1 != --usability ]]; then
    printf 'Usage: %s [--database|--desktop|--business|--quality-data|--qa|--local-config|--managed|--calendar|--usability]\n' "$0" >&2
    exit 2
fi
if [[ -z ${KA_RUNTIME_CLASSPATH:-} ]]; then
    exec scripts/setup-cloud.sh "$PWD/scripts/verify-foundation.sh" "$@"
fi

maven_options=("-Dmaven.repo.local=$KA_MAVEN_REPO")
if [[ -n ${KA_MAVEN_SETTINGS:-} ]]; then
    maven_options+=(--settings "$KA_MAVEN_SETTINGS")
fi
mvn --batch-mode --no-transfer-progress "${maven_options[@]}" clean verify
test_classpath='target/test-classes:target/KA-Barbershop.jar'

scratch=$(mktemp -d /tmp/ka-barbershop-pg.XXXXXX)
cleanup() {
    local status=$?
    if ((status)) && [[ -f "$scratch/server.log" ]]; then
        tail -n 30 "$scratch/server.log" >&2
    fi
    if [[ -f "$scratch/data/postmaster.pid" ]]; then
        pg_ctl -D "$scratch/data" --mode=immediate --wait stop >/dev/null
    fi
    rm -rf -- "$scratch"
}
trap cleanup EXIT
export XDG_CONFIG_HOME="$scratch/user-config"

port=$(python3 - <<'PY'
import socket

with socket.socket() as listener:
    listener.bind(('127.0.0.1', 0))
    print(listener.getsockname()[1])
PY
)
db_password=$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')
(umask 077; printf '%s\n' "$db_password" > "$scratch/password")
initdb -D "$scratch/data" --username=postgres --auth-local=trust --auth-host=scram-sha-256 \
    --pwfile="$scratch/password" --encoding=UTF8 --no-locale >/dev/null
rm -- "$scratch/password"
server_options="-h 127.0.0.1 -p $port -k $scratch -c timezone=Asia/Hebron"
pg_ctl -D "$scratch/data" -o "$server_options" \
    -l "$scratch/server.log" --wait start

connection=(--host="$scratch" --port="$port" --username=postgres --no-password)
createdb "${connection[@]}" ka_foundation
psql "${connection[@]}" --dbname=ka_foundation -X -v ON_ERROR_STOP=1 --single-transaction \
    --file=creatingAndAlter.sql --file=insertStatments.sql
psql "${connection[@]}" --dbname=ka_foundation -X -v ON_ERROR_STOP=1 \
    --file=src/test/resources/verify-schema.sql

jdbc_url="jdbc:postgresql://127.0.0.1:$port/ka_foundation?connectTimeout=5&socketTimeout=10"
if [[ ${1:-} == --database ]]; then
    KA_DB_URL="$jdbc_url" KA_DB_USER=postgres KA_DB_PASSWORD="$db_password" \
        java -cp "$test_classpath" \
        com.kabarbershop.database.DatabaseIntegration "$scratch/data" "$scratch/server.log" "$server_options"
    exit
fi

export KA_DB_URL="$jdbc_url" KA_DB_USER=postgres KA_DB_PASSWORD="$db_password"
if [[ ${1:-} == --calendar ]]; then
    xvfb-run --auto-servernum --server-args='-screen 0 1920x1080x24' \
        java -cp "$test_classpath" com.kabarbershop.desktop.CalendarIntegration target/calendar-screenshots
    exit
fi
if [[ ${1:-} == --usability ]]; then
    xvfb-run --auto-servernum --server-args='-screen 0 1920x1080x24' \
        java -Dawt.useSystemAAFontSettings=on -cp "$test_classpath" \
        com.kabarbershop.desktop.UsabilityWalkthrough target/usability-screenshots
    exit
fi
if [[ ${1:-} == --managed ]]; then
    xvfb-run --auto-servernum --server-args='-screen 0 1280x800x24' \
        java -cp "$test_classpath" com.kabarbershop.desktop.ManagedStartupIntegration target/KA-Barbershop.jar
    exit
fi
if [[ ${1:-} == --local-config ]]; then
    xvfb-run --auto-servernum --server-args='-screen 0 1280x800x24' \
        java -cp "$test_classpath" com.kabarbershop.desktop.DatabaseStartupIntegration target/KA-Barbershop.jar
    exit
fi
if [[ ${1:-} == --quality-data ]]; then
    exec_status=0
    java -cp "$test_classpath" \
        com.kabarbershop.database.QualityDatabase || exec_status=$?
    exit "$exec_status"
fi
if [[ ${1:-} == --desktop || ${1:-} == --business || ${1:-} == --qa ]]; then
    display_size=1600x900
    if [[ ${1:-} == --qa ]]; then display_size=1920x1080; fi
    xvfb-run --auto-servernum --server-args="-screen 0 ${display_size}x24" \
        java -Dawt.useSystemAAFontSettings=on -cp "$test_classpath" \
        com.kabarbershop.desktop.DesktopIntegration target/desktop-screenshots \
        "$scratch/data" "$scratch/server.log" "$server_options" "${1:-}"
    exit
fi

KA_SMOKE_JDBC_URL="$jdbc_url" \
KA_SMOKE_DB_PASSWORD="$db_password" \
    xvfb-run --auto-servernum --server-args='-screen 0 1280x800x24' \
    java -cp "$test_classpath" \
    com.kabarbershop.FoundationSmoke target/foundation-swing.png
