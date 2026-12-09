# 01 — Architecture and code

This document describes the system as verified in this clean repository.
Schema detail is in [DB.md](DB.md). Operation is in [03-entorno-y-frontend.md](03-entorno-y-frontend.md).

## Structure and build [Verified — code]

```text
LibaaS-UPN/
├── pom.xml / mvnw / mvnw.cmd / mvn.cmd   # Maven and local compatibility
├── Dockerfile / docker-compose.yml       # image and local services
├── src/libreria/
│   ├── dao/        # data access per table
│   ├── filtros/    # tenant routing, auth, CSRF, no-cache
│   ├── models/     # entities and business rules
│   ├── servlets/   # HTTP controllers
│   └── util/       # DB pool, branding, PDF, security, tenant helpers
├── test/                                 # JUnit, real MySQL, JS and infra tests
├── WebContent/                           # JSP, JSPF, css, js, images, WEB-INF
├── database/                             # demo dump and schema-only snapshot
├── deploy/aws/                           # reference Compose, nginx, and scripts
└── scripts/                              # PowerShell init and check scripts
```

Maven packages the WAR. The `Dockerfile` is multi-stage: Maven on JDK 21 builds,
Tomcat 11 on JDK 21 runs. `mvn.cmd` redirects to the wrapper for editor compatibility.
Images and logos are written outside `WebContent` and outside the WAR,
in a per-store folder under `UPLOADS_DIR`.

## Current data model [Verified — code]

- **15 tables and 3 views**, charset `utf8mb4_unicode_ci`.
- Central table `tenants`: unique slug, series `A001`–`Z001` (max 26 stores),
  own correlative, `activo`, `configuracion_json`, plan expiry, and subscription state.
- `tenant_id` on business entities. Composite unique keys per store for email, DNI,
  employee code, categories, series/correlative, and order.
- Composite foreign keys per tenant. `pedido_items.tenant_id` is required.
  Generated global columns enforce account uniqueness. Views use `SQL SECURITY INVOKER`.
- `series_historial` and `purgas_archivos` survive a store deletion on purpose.
  They keep used series and the image cleanup queue.
- Views count sales with a receipt issued when the order is confirmed,
  in the same transaction. `INVOKER` does not replace tenant filtering in the app.

Tables: `tenants`, `series_historial`, `administradores`, `clientes`, `categorias`,
`codigos_promo`, `codigos_promo_usos`, `productos`, `pedidos`, `pedido_items`,
`comprobantes`, `preferencias_accesibilidad`, `permisos_soporte`, `auditoria_soporte`,
`purgas_archivos`.
Views: `vista_clientes_resumen`, `vista_top_productos`, `vista_ventas_categoria`.

## DAO layer [Verified — code]

DAO classes use `PreparedStatement`. Business DAOs filter by the tenant in context.
SQL constraints support that filter; they do not replace it. Key points:

- `PedidoDAO.crear` is transactional: it inserts the order, decrements stock with
  `UPDATE ... WHERE stock >= ?`, and records coupon use in one transaction.
  A `SELECT ... FOR UPDATE` lock on the customer prevents duplicate purchases.
- Cancelling a pending order restores stock once and frees the coupon use.
  Confirming an order issues the receipt idempotently and consumes the coupon for good.
- Series and correlative come from the store row with a pessimistic lock.
  They never derive from a global auto-increment.
- A request identifier and hash prevent a retry from creating a duplicate order.
- HikariCP pool (`LibaaS-Pool`) reuses JDBC connections.
  Per-store serialized writes use a single connection, hold the `GET_LOCK` on it,
  and release it before they return the connection to the pool.
  `ConexionBD` health checks answer within a caller-bounded wait.

Main DAOs: `AdministradorDAO`, `ClienteDAO`, `ComprobanteDAO`, `CuponDAO`,
`PedidoDAO`, `PlataformaDAO`, `PreferenciasAccesibilidadDAO`, `ProductoDAO`,
`SoporteDAO`, `TenantDAO`. `StockInsuficienteException` reports a stock race.

## Servlets and filters [Verified — code]

Filters:

- `TenantFilter` (`/*`) resolves the slug from the URL, skips reserved resources
  (`css`, `js`, `images`, `health`, `uploads`, `404.jsp`), returns 404 for missing
  or inactive stores, and clears the `ThreadLocal` in `finally`.
- `AuthFilter` runs on `REQUEST` and `FORWARD`. It distinguishes JSP pages
  (redirect to login) from servlets (401 JSON).
- `CsrfFilter` runs on `REQUEST` and `FORWARD` for mutating store endpoints.
- `NoCacheFilter` sets no-store headers on sensitive endpoints.

`TenantContext` plus per-store session and cart allow two store tabs at once
with no context cross-over.

Main endpoints (relative to the context, usually under `/{slug}/`):

| Servlet | URL pattern | Role |
| --- | --- | --- |
| `HealthServlet` | `/health`, `/salud` | health + DB check |
| `LoginServlet` / `LogoutServlet` | `/LoginServlet`, `/LogoutServlet` | sign-in / sign-out |
| `RegistroServlet` | `/RegistroServlet` | customer sign-up |
| `AltaTiendaServlet` | `/registro-tienda` | store sign-up |
| `ProductoServlet` | `/ProductoServlet` | catalog admin |
| `PedidoServlet` | `/PedidoServlet` | orders |
| `ClienteServlet` | `/ClienteServlet` | customers |
| `CuponServlet` | `/CuponServlet`, `/api/cupones` | coupons |
| `EmpleadoServlet` | `/EmpleadoServlet` | staff |
| `PlanServlet` | `/plan` | plans and quotas |
| `ConfiguracionServlet` | `/ConfiguracionServlet` | store settings |
| `SoporteServlet` | `/soporte` | temporary support |
| `ReporteServlet` | `/ReporteServlet`, `/reporte` | reports (PDF/JSON) |
| `ReciboServlet` | `/recibo`, `/recibo/*` | receipt PDF |
| `PlataformaServlet` | `/PlataformaServlet` | SuperAdmin console |
| `AccesibilidadServlet` | `/api/accesibilidad` | accessibility prefs |
| `ImageServlet` | `/uploads/*` | uploaded images |

`PlataformaServlet` requires the `X-CSRF-Token` header on POST and answers with
`Cache-Control: no-store`. Global aggregates are a separate operation,
with no per-store breakdown.

## Authentication and roles [Verified — code]

- Passwords use jBCrypt (cost 10). Comparison happens in Java, never in SQL.
- The session ID regenerates on sign-in and on sign-up.
- Staff login is email + password + employee code.
  Roles: `SUPERADMIN`, `ADMIN`, `VENDEDOR`. Customers register per store.
- One customer email may exist in several stores with independent credentials.
  Admin accounts belong to one store.
- There is no anonymous purchase and no fallback demo customer.
  Saving an order requires a customer session.
- Login attempts are rate-limited by `ControlIntentosLogin`.
- The SuperAdmin sees no private data by default. The store owner grants a
  one-hour permission, revocable at once. Each private access checks the permission
  and writes to `auditoria_soporte`. The SuperAdmin cannot create coupons
  and cannot authorize himself.
- Session cookie: `HttpOnly`, `Secure`, `SameSite=Lax` (see `web.xml` and `META-INF/context.xml`).

## Plans [Verified — code]

`PlanLimits` defines quotas. The store owner admin does not consume a seller quota.

| Plan | Active products | Active sellers | Monthly reference price |
| --- | ---: | ---: | ---: |
| `BASICO` | 25 | 2 | USD 10 |
| `PLUS` | 50 | 5 | USD 25 |
| `MAX` | no commercial limit | 10 | USD 60 |

Plans last 30 days. Renewal adds 30 days. A downgrade fails if current
active products or sellers exceed the new plan quotas.

## Frontend [Verified — code]

19 JSP pages with no framework, plus own JavaScript and CSS.
Shared fragments cover header/theme, admin menu, accessibility, CSRF, and the
SuperAdmin guard. The menu shows only the sections allowed for the role,
marks the active section with `aria-current="page"`, and reflows on small screens.
`TenantBranding` resolves the store logo and falls back to the default
if the path is missing or belongs to another store.
Accessibility colors change the CSS variables used by `style.css`.
They do not change data, prices, or images.

## Configuration [Verified — code]

`ConexionBD` reads `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`,
and `DB_SSL_MODE` from the environment first, then from Java system properties,
with hot reload. Secrets live in `.env` (ignored by Git) or in a private file
per instance. `.env.example` and the AWS template hold no real values.

| Variable | Default | Use |
| --- | --- | --- |
| `APP_PORT` | `8080` | HTTP port published on the host |
| `DB_PORT` | `3307` on host, `3306` in Compose | MySQL port |
| `DB_NAME` | `libaas_upn` | application database |
| `DB_USER` | `libaas_app` | application user |
| `DB_PASSWORD` | — | application password (set it in `.env`) |
| `DB_ROOT_PASSWORD` | — | MySQL root password (set it in `.env`) |
| `DB_SSL_MODE` | `PREFERRED` | `PREFERRED`, `REQUIRED`, `VERIFY_CA`, `VERIFY_IDENTITY` |
| `UPLOADS_DIR` | `/var/lib/libaas/uploads` | uploaded images, outside the WAR |

The first platform account is created with `libreria.util.Bootstrap`, which reads
`LIBAAS_SUPERADMIN_EMAIL`, `LIBAAS_SUPERADMIN_CODE`, and
`LIBAAS_SUPERADMIN_PASSWORD` (minimum 12 characters).

## Design decisions in force

1. Admin model: one platform SuperAdmin plus per-store administrators.
2. Receipts: independent series and correlative per store, assigned in transaction.
3. No anonymous purchase.
4. No ODS-linked purchase discounts. Accessibility is the ODS 10 measure.
5. Maximum 26 stores, series `A001`–`Z001`, with no series reuse.

## From legacy to current state

The initial inventory was single-tenant, with no Maven, no tests, and credentials in code.
Those points are resolved: credentials are externalized, access control is centralized,
price and totals are computed on the server, product deletion is logical,
views filter by tenant, JSP output is escaped, and the WAR carries one JDBC driver.
They are not open risks.

Live limits: the CSRF/CSP audit is incomplete, and the full visual review of
accessibility and responsive layout is still pending.
