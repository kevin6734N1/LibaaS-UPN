#!/usr/bin/env bash
# =================================================================
# LibaaS - Script de Parada Ordenada de Servicios (AWS EC2)
# =================================================================
# Regla: 1. Backup de seguridad -> 2. Parada limpia de App -> 3. Parada limpia de DB
# Variables: mismo archivo que start_services.sh (ENV_FILE, por defecto
# /home/ec2-user/libaas-secrets/app.env, fuera del repo).
# MySQL corre como contenedor libaas-mysql-prod; docker-compose.db.yml
# está OBSOLETO y ya no se usa (I7, #14).
# =================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
AWS_DIR="$(dirname "${SCRIPT_DIR}")"

cd "${AWS_DIR}"

ENV_FILE="${ENV_FILE:-/home/ec2-user/libaas-secrets/app.env}"

if [ ! -f "${ENV_FILE}" ]; then
    echo "ERROR: Archivo de variables no encontrado en ${ENV_FILE}."
    echo "Configúralo y define LIBAAS_NODE_ROLE=app|db antes de detener servicios."
    exit 1
fi
set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a
NODE_ROLE="${1:-${LIBAAS_NODE_ROLE:-}}"
case "${NODE_ROLE}" in
    app|db) ;;
    *) echo "ERROR: Define LIBAAS_NODE_ROLE=app|db o pasa app|db como argumento."; exit 1 ;;
esac

echo "=========================================================="
echo "Iniciando detención ordenada de LibaaS..."
echo "=========================================================="

# 1. Realizar backup de seguridad previo al apagado
if [ "${NODE_ROLE}" = "db" ]; then
    echo "Generando copia de seguridad de cierre..."
    # Con set -e, un backup fallido impide la parada de MySQL.
    bash "${SCRIPT_DIR}/backup_mysql.sh"
fi

# 2. Si este nodo es la EC2 de Aplicación
if [ "${NODE_ROLE}" = "app" ]; then
    echo "Deteniendo contenedores de aplicación (Tomcat y Nginx) con drenaje de conexiones..."
    docker compose -f docker-compose.app.yml --env-file "${ENV_FILE}" stop -t 15
    echo "Contenedores de aplicación detenidos."
fi

# 3. Si este nodo es la EC2 de Base de Datos
if [ "${NODE_ROLE}" = "db" ]; then
    echo "Deteniendo contenedor MySQL 8.4 de forma limpia..."
    docker stop -t 30 libaas-mysql-prod
    echo "Contenedor de base de datos detenido."
fi

echo "=========================================================="
echo "Servicios detenidos limpiamente."
echo "Ahora puede detener las instancias EC2 desde la consola de AWS para no consumir créditos de cómputo."
echo "=========================================================="
