# LibaaS-UPN

**LibaaS-UPN** es un prototipo académico de **Librería como Servicio (LaaS) multi-tenant**: una sola aplicación web atiende varias librerías independientes, cada una con su propia URL, catálogo, pedidos, personal y personalización visual, manteniendo los datos aislados por tienda.

> **Alcance:** prototipo de curso. El pago es simulado, los comprobantes son internos (no tributarios) y no hay pasarela de pagos ni facturación electrónica. No está pensado para producción.

## Funcionalidades

- **Tiendas por URL**: cada librería vive en `/{slug}/` (por ejemplo `/demo-a/` y `/demo-b/`).
- **Aislamiento multi-tenant**: todas las tablas llevan `tenant_id`, con claves compuestas y filtros por contexto de tienda.
- **Catálogo y stock**: categorías, productos, imágenes y control de existencias.
- **Carrito y pedidos**: delivery o recojo, cupones y comprobante PDF por pedido.
- **Roles**: SuperAdmin de plataforma, administrador de tienda, vendedor y cliente.
- **Panel SuperAdmin**: alta, suspensión y reactivación de librerías, planes y reportes globales.
- **Planes y límites**: `BASICO`, `PLUS` y `MAX` con cupos de productos y personal.
- **Accesibilidad**: perfiles de daltonismo y lectura por voz.
- **Seguridad**: contraseñas con bcrypt, tokens CSRF, cookies `SameSite=Lax`, bloqueo por intentos fallidos de login y escape de salida en JSP.

## Stack

| Capa | Tecnología |
| --- | --- |
| Lenguaje | Java 17 (compilado con JDK 21) |
| Web | Jakarta Servlet 6.0 y JSP 3.1 sobre Apache Tomcat 11 |
| Base de datos | MySQL 8.4, pool de conexiones con HikariCP |
| Build | Maven Wrapper (`mvnw`) + `Dockerfile` multi-etapa |
| Pruebas | JUnit 5, AssertJ, Mockito, `node --test` |
| Orquestación | Docker Compose |

## Requisitos

- **Docker Desktop** con motor Linux (ruta recomendada) y 4 GB de RAM disponibles.
- Alternativa nativa: JDK 21, Maven 3.9, Tomcat 11 y MySQL 8.4.
- Puertos libres: **8080** para la aplicación y **3307** para MySQL (se cambian con `APP_PORT` y `DB_PORT`).

## Arranque rápido con Docker

```bash
# 1. Configuración local (elige contraseñas propias)
cp .env.example .env

# 2. Base de datos
docker compose up -d db

# 3. Estructura y datos genéricos de demostración
docker exec -i libaas-upn-mysql \
  sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot libaas_upn' \
  < database/libaas_upn.sql

# 4. Aplicación (la primera vez compila y descarga dependencias: 2-5 min)
docker compose up -d --build app

# 5. Comprobación
curl http://localhost:8080/LibaaS/health
```

En Windows con PowerShell puedes usar el inicializador, que hace los pasos 2 y 3 por ti:

```powershell
Copy-Item .env.example .env
.\scripts\Initialize-LibaaS.ps1 -Demo
docker compose up -d --build app
```

Abre **http://localhost:8080/LibaaS/** y entrarás a la tienda de demostración `demo-a`.

Para reiniciar desde cero, borra contenedores y volúmenes:

```bash
docker compose down -v
```

> El dump no crea la base: se importa en la que crea Docker Compose a partir de `DB_NAME`. Si cambias ese nombre en `.env`, usa el mismo al importar.

## Rutas principales

| Ruta | Descripción |
| --- | --- |
| `/LibaaS/` | Redirige a la tienda `demo-a` |
| `/LibaaS/demo-a/` y `/LibaaS/demo-b/` | Tiendas de demostración |
| `/LibaaS/demo-a/login.jsp` | Login de tienda (administrador, vendedor o cliente) |
| `/LibaaS/login.jsp` | Página de login genérica (el envío requiere una tienda en la URL) |
| `/LibaaS/registro-tienda.jsp` | Alta de una librería nueva |
| `/LibaaS/superadmin.jsp` | Panel de plataforma |
| `/LibaaS/superadmin-librerias.jsp` | Gestión de librerías |
| `/LibaaS/superadmin-reportes.jsp` | Reportes globales |
| `/LibaaS/health` | Estado de la aplicación y su conexión a MySQL |

## Cuentas de demostración

Todas usan la contraseña pública **`DemoLibaaS2026!`**. Los correos son ficticios (`@demo.test`).

| Rol | Correo | Código | Tienda |
| --- | --- | --- | --- |
| SuperAdmin | `superadmin@demo.test` | `SA-001` | plataforma |
| Administrador | `admin@demo-a.test` | `ADM-001` | `demo-a` |
| Administrador | `admin@demo-b.test` | `ADM-001` | `demo-b` |
| Vendedor | `vendedor@demo-a.test` | `VEN-001` | `demo-a` |
| Vendedor | `vendedor@demo-b.test` | `VEN-001` | `demo-b` |
| Cliente | `cliente@demo.test` | — | `demo-a` y `demo-b` |

El SuperAdmin inicia sesión desde el login de una tienda (por ejemplo `/LibaaS/demo-a/login.jsp`) con su correo y el código `SA-001`; al validarse, el sistema lo redirige al panel global `/LibaaS/superadmin.jsp`.

## Estructura del proyecto

```
src/libreria/
  dao/         acceso a datos por tabla
  filtros/     enrutado de tenant, autenticación, CSRF, caché
  models/      entidades y reglas de negocio
  servlets/    controladores HTTP
  util/        conexión BD, branding, PDF, seguridad y utilidades
test/          pruebas Java (JUnit) y de frontend (node --test)
WebContent/    JSP, CSS, JavaScript, imágenes y WEB-INF
database/      dump de demostración y esquema para pruebas
deploy/aws/    configuración de referencia del despliegue del curso (nginx, Compose, scripts)
scripts/       utilidades de inicialización y verificación (PowerShell)
Dockerfile, docker-compose.yml
```

## Base de datos

- **`database/libaas_upn.sql`**: dump de demostración con las **15 tablas** y **3 vistas** del esquema multi-tenant y datos ficticios de dos librerías. Es el punto de partida del proyecto.
- **`database/schema_multitenant.sql`**: solo estructura, sin datos. Se usa para preparar la base de pruebas (`libaas_upn_test`).
- Las contraseñas se almacenan con **bcrypt**; no hay credenciales ni datos reales en el repositorio.

Tablas: `tenants`, `series_historial`, `administradores`, `clientes`, `categorias`, `codigos_promo`, `codigos_promo_usos`, `productos`, `pedidos`, `pedido_items`, `comprobantes`, `preferencias_accesibilidad`, `permisos_soporte`, `auditoria_soporte` y `purgas_archivos`.
Vistas: `vista_clientes_resumen`, `vista_top_productos` y `vista_ventas_categoria`.

## Pruebas

Las pruebas Java usan una base separada (`libaas_upn_test`) para no tocar la de desarrollo:

```powershell
.\scripts\Initialize-LibaaS.ps1 -DbName libaas_upn_test -SeedTestShops
.\mvnw.cmd test
```

```bash
node --test test/js/*.test.cjs test/infra/*.test.cjs
```

La verificación del WAR empaquetado (un único driver JDBC) es opcional:

```powershell
.\mvnw.cmd package
.\scripts\Test-War.ps1
```

## Configuración

Variables leídas desde `.env` (Docker Compose) o del entorno del proceso:

| Variable | Por defecto | Uso |
| --- | --- | --- |
| `APP_PORT` | `8080` | Puerto HTTP publicado por la aplicación |
| `DB_PORT` | `3307` | Puerto de MySQL en el host |
| `DB_NAME` | `libaas_upn` | Base de datos de la aplicación |
| `DB_USER` | `libaas_app` | Usuario de aplicación |
| `DB_PASSWORD` | — | Contraseña del usuario de aplicación |
| `DB_ROOT_PASSWORD` | — | Contraseña de `root` de MySQL |
| `DB_SSL_MODE` | `PREFERRED` | Modo TLS de la conexión JDBC |
| `UPLOADS_DIR` | `/var/lib/libaas/uploads` | Imágenes subidas, fuera del WAR |

La cuenta de plataforma inicial se puede crear con `libreria.util.Bootstrap`, que lee `LIBAAS_SUPERADMIN_EMAIL`, `LIBAAS_SUPERADMIN_CODE` y `LIBAAS_SUPERADMIN_PASSWORD` (mínimo 12 caracteres).

## Documentación

La documentación técnica completa está en [`Docs/`](Docs/README.md):

- [Estado actual](Docs/00-estado-actual.md) · [Arquitectura y código](Docs/01-arquitectura-y-codigo.md) · [Bitácora y pruebas](Docs/02-bitacora-y-pruebas.md)
- [Entorno y frontend](Docs/03-entorno-y-frontend.md) · [Base de datos](Docs/DB.md) · [Guía de demo](Docs/GUIA_DEMO_AVANCE.md)
- [Despliegue de referencia en AWS](Docs/04-despliegue-y-demo-aws.md) · [Reglas de Git](Docs/AGENTS.md)

Es una versión saneada: no contiene secretos de configuración, direcciones privadas, IDs de infraestructura ni datos reales. Solo conserva las cuentas ficticias de demostración (`@demo.test`).

## Despliegue de referencia

`deploy/aws/` conserva la configuración del despliegue del curso (nginx como proxy inverso, Compose por rol y scripts de respaldo), como referencia de cómo se llevó el prototipo a dos instancias EC2. No es necesario para ejecutar el proyecto en local. El detalle operativo, ya sin valores reales, está en [Docs/04-despliegue-y-demo-aws.md](Docs/04-despliegue-y-demo-aws.md).

## Límites del prototipo

- Pago simulado y comprobantes internos, sin integración tributaria.
- Sin HTTPS en local; TLS queda fuera del alcance del repositorio.
- Una sola instancia de aplicación: no hay cola ni sesiones distribuidas.
- Sin respaldos automáticos ni monitoreo.
- Pensado para demostración y estudio, no para uso comercial.
