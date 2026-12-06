#!/usr/bin/env bash
# =================================================================
# LibaaS - Script de Recuperación Ante Desastres (Restore MySQL)
# =================================================================
# Objetivo: Restaurar la base de datos completa de LibaaS en < 1 hora.
# Parámetros: [ruta_archivo_backup.sql.gz] (opcional, si se omite usa el más reciente)
# =================================================================

set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/var/backups/libaas/mysql}"
LOG_FILE="/var/log/libaas/restore.log"
TARGET_FILE="${1:-}"

mkdir -p "$(dirname "${LOG_FILE}")"

log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $1" | tee -a "${LOG_FILE}"
}

# Si no se pasó archivo, buscar el backup más reciente
if [ -z "${TARGET_FILE}" ]; then
    TARGET_FILE=$(find "${BACKUP_DIR}" -name "libaas_backup_*.sql.gz" -type f -printf '%T@ %p\n' 2>/dev/null | sort -nr | head -n1 | cut -d' ' -f2-)
fi

if [ -z "${TARGET_FILE}" ] || [ ! -f "${TARGET_FILE}" ]; then
    log "ERROR: No se encontró ningún archivo de backup válido en ${BACKUP_DIR}."
    exit 1
fi

log "=========================================================="
log "INICIANDO RECUPERACIÓN ANTE DESASTRES DE LIBAAS"
log "Archivo objetivo: ${TARGET_FILE}"
log "=========================================================="

# Validar integridad del archivo gzip
log "Validando integridad del archivo comprimido..."
if ! gzip -t "${TARGET_FILE}"; then
    log "ERROR FATAL: El archivo ${TARGET_FILE} está dañado o corrupto. Abortando restauración."
    exit 1
fi
log "Integridad de archivo verificada (OK)."

DB_USER="${DB_USER:-libaas_app}"
DB_PASSWORD="${DB_PASSWORD:-}"
DB_NAME="${DB_NAME:-libaas_upn}"
DB_CONTAINER="${DB_CONTAINER:-libaas-mysql-prod}"

if [ -z "${DB_PASSWORD}" ]; then
    log "ERROR: Variable DB_PASSWORD no definida."
    exit 1
fi

START_TIME=$(date +%s)

if command -v docker >/dev/null 2>&1 && docker ps --format '{{.Names}}' | grep -q "^${DB_CONTAINER}$"; then
    log "Restaurando sobre contenedor Docker: ${DB_CONTAINER}..."
    gunzip -c "${TARGET_FILE}" | docker exec -i -e MYSQL_PWD="${DB_PASSWORD}" "${DB_CONTAINER}" \
        mysql -u "${DB_USER}" "${DB_NAME}"
else
    log "Restaurando mediante cliente mysql local..."
    gunzip -c "${TARGET_FILE}" | MYSQL_PWD="${DB_PASSWORD}" mysql \
        -h "${DB_HOST:-127.0.0.1}" \
        -P "${DB_PORT:-3306}" \
        -u "${DB_USER}" \
        "${DB_NAME}"
fi

END_TIME=$(date +%s)
DURATION=$((END_TIME - START_TIME))

log "SUCCESS: Base de datos ${DB_NAME} restaurada exitosamente en ${DURATION} segundos."
if [ "$DURATION" -le 3600 ]; then log "Restauración SQL dentro del objetivo de una hora; verificar aplicación e imágenes antes de declarar servicio recuperado."; else log "Restauración SQL excedió el objetivo de una hora."; fi
log "=========================================================="
