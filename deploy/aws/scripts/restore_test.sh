#!/usr/bin/env bash
# =================================================================
# LibaaS - Ensayo de restauracion cronometrada (F3 / C4 / R2)
# =================================================================
# Descarga un dump desde Google Drive, lo importa en un esquema
# aparte, compara el numero de filas de todas las tablas con el
# esquema de produccion, anota el tiempo y elimina el esquema temporal.
# Uso: ./restore_test.sh [libaas_backup_YYYYMMDD_HHMMSS.sql.gz]
# Si no se pasa nombre, se usa el mas reciente de Drive.
# =================================================================

set -euo pipefail

SECRET_FILE="${DB_SECRET_FILE:-/home/ec2-user/libaas-secrets/db.env}"
if [ -f "$SECRET_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$SECRET_FILE"
  set +a
fi

# La restauracion usa root cuando esta disponible: el dump incluye
# routinas/triggers con DEFINER que el usuario de aplicacion no puede crear.
ROOT_SECRET_FILE="${ROOT_SECRET_FILE:-/home/ec2-user/libaas-secrets/db-root.env}"
if [ -f "$ROOT_SECRET_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$ROOT_SECRET_FILE"
  set +a
  if [ -n "${DB_ROOT_PASSWORD:-}" ]; then
    DB_USER=root
    DB_PASSWORD="$DB_ROOT_PASSWORD"
  fi
fi

RCLONE_BIN="${RCLONE_BIN:-/home/ec2-user/rclone}"
RCLONE_CONF="${RCLONE_CONF:-/home/ec2-user/.config/rclone/rclone.conf}"
RCLONE_REMOTE="${RCLONE_REMOTE:-libaasdrive}"
DB_CONTAINER="${DB_CONTAINER:-libaas-mysql-prod}"
DB_USER="${DB_USER:-libaas_app}"
DB_PASSWORD="${DB_PASSWORD:-}"
DB_NAME="${DB_NAME:-libaas_upn}"
RESTORE_DB="${RESTORE_DB:-libaas_restore_test}"

if [ -z "$DB_PASSWORD" ]; then
  echo "ERROR: DB_PASSWORD no definida." >&2
  exit 1
fi

FILE="${1:-}"
if [ -z "$FILE" ]; then
  FILE=$("$RCLONE_BIN" --config "$RCLONE_CONF" lsjson "$RCLONE_REMOTE:" 2>/dev/null \
    | grep -o '"Name":"libaas_backup_[^"]*\.sql\.gz"' \
    | sed 's/"Name":"//; s/"$//' \
    | sort | tail -1 || true)
fi
if [ -z "$FILE" ]; then
  echo "ERROR: no se encontro dump en Drive." >&2
  exit 1
fi

LOCAL="/tmp/$FILE"
echo "Descargando $FILE desde Drive..."
"$RCLONE_BIN" --config "$RCLONE_CONF" copyto "${RCLONE_REMOTE}:${FILE}" "$LOCAL"
if ! gzip -t "$LOCAL"; then
  echo "ERROR: dump descargado corrupto." >&2
  exit 1
fi

mysql_exec() {
  local sql="$1"
  local db="${2:-}"
  if command -v docker >/dev/null 2>&1 && sudo docker ps --format '{{.Names}}' | grep -qx "$DB_CONTAINER"; then
    if [ -n "$db" ]; then
      sudo docker exec -e MYSQL_PWD="$DB_PASSWORD" "$DB_CONTAINER" mysql -u "$DB_USER" "$db" -e "$sql"
    else
      sudo docker exec -e MYSQL_PWD="$DB_PASSWORD" "$DB_CONTAINER" mysql -u "$DB_USER" -e "$sql"
    fi
  else
    if [ -n "$db" ]; then
      MYSQL_PWD="$DB_PASSWORD" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$db" -e "$sql"
    else
      MYSQL_PWD="$DB_PASSWORD" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -e "$sql"
    fi
  fi
}

START=$(date +%s)
echo "Creando esquema temporal $RESTORE_DB..."
mysql_exec "DROP DATABASE IF EXISTS \`$RESTORE_DB\`; CREATE DATABASE \`$RESTORE_DB\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

echo "Importando dump..."
if command -v docker >/dev/null 2>&1 && sudo docker ps --format '{{.Names}}' | grep -qx "$DB_CONTAINER"; then
  zcat "$LOCAL" | sudo docker exec -i -e MYSQL_PWD="$DB_PASSWORD" "$DB_CONTAINER" mysql -u "$DB_USER" "$RESTORE_DB"
else
  zcat "$LOCAL" | MYSQL_PWD="$DB_PASSWORD" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$RESTORE_DB"
fi

echo "Comparando filas por tabla..."
TABLES=$(mysql_exec "SELECT table_name FROM information_schema.tables WHERE table_schema='$DB_NAME' ORDER BY table_name;" | tail -n +2)
FAILED=0
for table in $TABLES; do
  prod=$(mysql_exec "SELECT COUNT(*) FROM \`$DB_NAME\`.\`$table\`;" | tail -n +2 | tr -d ' ')
  test=$(mysql_exec "SELECT COUNT(*) FROM \`$RESTORE_DB\`.\`$table\`;" | tail -n +2 | tr -d ' ')
  if [ "$prod" != "$test" ]; then
    echo "  DIFERENCIA $table: produccion=$prod restaurado=$test"
    FAILED=1
  else
    echo "  OK $table: $prod filas"
  fi
done

END=$(date +%s)
ELAPSED=$((END - START))

if [ "$FAILED" -eq 0 ]; then
  echo "RESTAURACION VERIFICADA en ${ELAPSED}s (esquema $RESTORE_DB)."
else
  echo "RESTAURACION CON DIFERENCIAS en ${ELAPSED}s." >&2
fi

echo "Eliminando esquema temporal..."
mysql_exec "DROP DATABASE IF EXISTS \`$RESTORE_DB\`;"
rm -f "$LOCAL"

exit "$FAILED"
