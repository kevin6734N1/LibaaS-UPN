#!/usr/bin/env bash
# =================================================================
# LibaaS - Respaldo de MySQL con copia externa (Google Drive)
# =================================================================
# Frecuencia: cada 30 minutos (cron en la EC2 de base)
# Retencion local: 48 horas. Retencion externa: la de la carpeta Drive.
# Nota de alcance: F12 descarto S3; para esta demo se usa Google Drive
# via rclone con un root_folder_id y un token OAuth guardado fuera del repo.
# =================================================================

set -euo pipefail

SECRET_FILE="${DB_SECRET_FILE:-/home/ec2-user/libaas-secrets/db.env}"
if [ -f "$SECRET_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$SECRET_FILE"
  set +a
fi

BACKUP_DIR="${BACKUP_DIR:-/home/ec2-user/libaas-backups/mysql}"
LOG_FILE="${LOG_FILE:-/home/ec2-user/libaas-logs/backup.log}"
RCLONE_BIN="${RCLONE_BIN:-/home/ec2-user/rclone}"
RCLONE_CONF="${RCLONE_CONF:-/home/ec2-user/.config/rclone/rclone.conf}"
RCLONE_REMOTE="${RCLONE_REMOTE:-libaasdrive}"
DB_CONTAINER="${DB_CONTAINER:-libaas-mysql-prod}"

DB_USER="${DB_USER:-libaas_app}"
DB_PASSWORD="${DB_PASSWORD:-}"
DB_NAME="${DB_NAME:-libaas_upn}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"

mkdir -p "$BACKUP_DIR" "$(dirname "$LOG_FILE")"

log() {
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] $1" | tee -a "$LOG_FILE"
}

if [ -z "$DB_PASSWORD" ]; then
  log "ERROR: DB_PASSWORD no definida (se esperaba en $SECRET_FILE)."
  exit 1
fi

TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILENAME="libaas_backup_${TIMESTAMP}.sql.gz"
DESTINATION="${BACKUP_DIR}/${BACKUP_FILENAME}"

log "INICIANDO dump transaccional de ${DB_NAME}..."

# El despliegue verificado corre MySQL en el contenedor libaas-mysql-prod
# dentro de la EC2 de base. Si no existe, se usa el cliente local.
DUMP_OK=0
if command -v docker >/dev/null 2>&1 && sudo docker ps --format '{{.Names}}' | grep -qx "$DB_CONTAINER"; then
  log "Extrayendo desde el contenedor ${DB_CONTAINER}..."
  if sudo docker exec -e MYSQL_PWD="$DB_PASSWORD" "$DB_CONTAINER" \
      mysqldump -u "$DB_USER" \
        --single-transaction --no-tablespaces --quick \
        --routines --triggers --hex-blob "$DB_NAME" | gzip -c > "$DESTINATION"; then
    DUMP_OK=1
  fi
else
  log "Extrayendo con mysqldump local..."
  if MYSQL_PWD="$DB_PASSWORD" mysqldump -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" \
      --single-transaction --no-tablespaces --quick \
      --routines --triggers --hex-blob "$DB_NAME" | gzip -c > "$DESTINATION"; then
    DUMP_OK=1
  fi
fi

if [ "$DUMP_OK" -ne 1 ] || ! gzip -t "$DESTINATION"; then
  log "ERROR: dump fallido o corrupto."
  rm -f "$DESTINATION"
  exit 1
fi

SIZE_HUMAN=$(du -h "$DESTINATION" | cut -f1)
log "DUMP OK: ${BACKUP_FILENAME} (${SIZE_HUMAN})."

# Copia fuera de la instancia (Google Drive)
if [ ! -x "$RCLONE_BIN" ] || [ ! -f "$RCLONE_CONF" ]; then
  log "ERROR: rclone o su configuracion no estan disponibles."
  exit 1
fi

if "$RCLONE_BIN" --config "$RCLONE_CONF" copyto "$DESTINATION" "${RCLONE_REMOTE}:${BACKUP_FILENAME}" >>"$LOG_FILE" 2>&1; then
  log "SUCCESS: copia externa verificada en Drive: ${BACKUP_FILENAME}"
else
  log "ERROR: no se pudo copiar el dump a Drive."
  exit 1
fi

# Rotacion local a 48 horas (2880 minutos)
DELETED_COUNT=$(find "$BACKUP_DIR" -name 'libaas_backup_*.sql.gz' -mmin +2880 -delete -print | wc -l)
log "Rotacion local: ${DELETED_COUNT} archivos antiguos eliminados."
log "PROCESO CONCLUIDO."
