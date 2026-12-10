#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
if [[ -z ${KA_RUNTIME_CLASSPATH:-} ]]; then
    exec scripts/setup-cloud.sh "$PWD/scripts/verify-foundation.sh" "$@"
fi

maven_options=("-Dmaven.repo.local=$KA_MAVEN_REPO")
if [[ -n ${KA_MAVEN_SETTINGS:-} ]]; then
    maven_options+=(--settings "$KA_MAVEN_SETTINGS")
fi
mvn --batch-mode --no-transfer-progress "${maven_options[@]}" clean verify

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
pg_ctl -D "$scratch/data" -o "-h 127.0.0.1 -p $port -k $scratch -c timezone=Asia/Hebron" \
    -l "$scratch/server.log" --wait start

connection=(--host="$scratch" --port="$port" --username=postgres --no-password)
createdb "${connection[@]}" ka_foundation
psql "${connection[@]}" --dbname=ka_foundation -X -v ON_ERROR_STOP=1 --single-transaction \
    --file=creatingAndAlter.sql --file=insertStatments.sql
psql "${connection[@]}" --dbname=ka_foundation -X -v ON_ERROR_STOP=1 \
    --file=src/test/resources/verify-schema.sql

KA_SMOKE_JDBC_URL="jdbc:postgresql://127.0.0.1:$port/ka_foundation?connectTimeout=5&socketTimeout=10" \
KA_SMOKE_DB_PASSWORD="$db_password" \
    xvfb-run --auto-servernum --server-args='-screen 0 1280x800x24' \
    java -cp "target/test-classes:target/classes:$KA_RUNTIME_CLASSPATH" \
    com.kabarbershop.FoundationSmoke target/foundation-swing.png
