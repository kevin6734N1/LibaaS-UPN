#!/usr/bin/env bash
# =================================================================
# LibaaS - Script de Inicio Ordenado de Servicios (AWS EC2)
# =================================================================
# Procedimiento verificado: el compose de la app se
# levanta con --env-file /home/ec2-user/libaas-secrets/app.env.
# Regla: 1. DB disponible -> 2. Aplicación y Proxy -> 3. Healthcheck
# El rol db está OBSOLETO (ver más abajo).
# =================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
AWS_DIR="$(dirname "${SCRIPT_DIR}")"

cd "${AWS_DIR}"

# Archivo de variables del procedimiento verificado. Vive fuera del repo,
# con permisos 600. Se puede cambiar exportando ENV_FILE.
ENV_FILE="${ENV_FILE:-/home/ec2-user/libaas-secrets/app.env}"

if [ ! -f "${ENV_FILE}" ]; then
    echo "ERROR: Archivo de variables no encontrado en ${ENV_FILE}."
    exit 1
fi

# Cargar variables de entorno (DB_HOST y DB_PORT para el chequeo de red)
set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

# El hostname automático de EC2 no identifica la función del nodo.
NODE_ROLE="${1:-${LIBAAS_NODE_ROLE:-}}"
case "${NODE_ROLE}" in
    app|db) ;;
    *) echo "ERROR: Define LIBAAS_NODE_ROLE=app|db o pasa app|db como argumento."; exit 1 ;;
esac

echo "=========================================================="
echo "Iniciando plataforma LibaaS en AWS EC2..."
echo "=========================================================="

# 1. Rol db: OBSOLETO (I7, #14)
# docker-compose.db.yml no se usa en producción: MySQL ya corre como
# contenedor libaas-mysql-prod (mysql:8.4) en la EC2 de base de datos.
# Ver docker-compose.db.yml.
if [ "${NODE_ROLE}" = "db" ]; then
    echo "Arrancando MySQL como contenedor libaas-mysql-prod."
    if ! docker start libaas-mysql-prod; then
        echo "ERROR: no se pudo arrancar libaas-mysql-prod."
        exit 1
    fi
    # Espera de salud: hasta 30s a que el contenedor este Running
    TIMEOUT=30
    COUNTER=0
    until [ "$(docker inspect -f '{{.State.Running}}' libaas-mysql-prod 2>/dev/null)" = "true" ]; do
        sleep 2
        COUNTER=$((COUNTER + 2))
        if [ "${COUNTER}" -ge "${TIMEOUT}" ]; then
            echo "ERROR: libaas-mysql-prod no alcanza el estado Running tras ${TIMEOUT}s."
            exit 1
        fi
        echo -n "."
    done
    echo "libaas-mysql-prod Running (OK)."
fi

# 2. Si este nodo es la EC2 de Aplicación
if [ -f "docker-compose.app.yml" ]; then
    echo "Verificando conectividad a la EC2 de Base de Datos (${DB_HOST}:${DB_PORT:-3306})..."

    # Intentar conexión con timeout
    TIMEOUT=30
    COUNTER=0
    until nc -z -v -w3 "${DB_HOST}" "${DB_PORT:-3306}" 2>/dev/null; do
        sleep 2
        COUNTER=$((COUNTER + 2))
        if [ "${COUNTER}" -ge "${TIMEOUT}" ]; then
            echo "ERROR: No se pudo conectar a la base de datos en ${DB_HOST}:${DB_PORT:-3306} tras ${TIMEOUT}s."
            echo "Asegúrese de que la EC2 DB está encendida y que el Security Group SG-DB permite tráfico desde SG-App."
            exit 1
        fi
        echo -n "."
    done
    echo -e "\nConectividad de red a EC2 DB establecida (OK)."

    echo "Iniciando contenedores Tomcat 11 y Nginx..."
    docker compose -f docker-compose.app.yml --env-file "${ENV_FILE}" up -d

    echo "Sondeando endpoint de salud /health..."
    HEALTH_TIMEOUT=60
    HEALTH_COUNTER=0
    HEALTH_OK=false

    until [ "${HEALTH_OK}" = true ]; do
        STATUS=$(curl -s -o /dev/null -w "%{http_code}" "http://localhost/health" || echo "000")
        if [ "${STATUS}" = "200" ]; then
            HEALTH_OK=true
            break
        fi
        sleep 3
        HEALTH_COUNTER=$((HEALTH_COUNTER + 3))
        if [ "${HEALTH_COUNTER}" -ge "${HEALTH_TIMEOUT}" ]; then
            echo "ALERTA: La aplicación demoró más de ${HEALTH_TIMEOUT}s en responder /health."
            docker compose -f docker-compose.app.yml --env-file "${ENV_FILE}" ps
            docker compose -f docker-compose.app.yml --env-file "${ENV_FILE}" logs app --tail 20
            exit 1
        fi
        echo -n "."
    done

    echo -e "\n=========================================================="
    echo "SUCCESS: LibaaS está completamente operativo y saludable."
    echo "Métricas del endpoint /health:"
    curl -s "http://localhost/health"
    echo -e "\n=========================================================="
fi
