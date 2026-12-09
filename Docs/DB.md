# DB.md — LibaaS-UPN database

Record of location, current schema, and executed migrations.
Concrete credential values live in `.env` or in private per-install files.
They never live in this repository.

## Where it is [Verified — code]

Development runs MySQL 8.4 inside Docker. These values are the defaults
in this clean repository. Change them in `.env` for your machine.

| Data | Value |
| --- | --- |
| Engine | MySQL 8.4, image `mysql:8.4` |
| Container | `libaas-upn-mysql`, host port 3307 (`DB_PORT`), internal 3306 |
| Development schema | `libaas_upn` (`DB_NAME`), charset `utf8mb4_unicode_ci` |
| Test schema | `libaas_upn_test` |
| Volume | `libaas_upn_mysql_data`, persistent in Compose |
| App user | `libaas_app` (`DB_USER`): DML on app data; no DDL grants in the demo setup |

`ConexionBD` reads environment variables first and Java properties after,
with hot reload. The default JDBC password is empty in code.
You must set a real password in `.env` for Docker; never commit it.

```bash
docker exec -it libaas-upn-mysql \
  sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot libaas_upn'
```

## Current schema [Verified — code]

- **15 tables and 3 views**, all `utf8mb4_unicode_ci`.
- Table `tenants`: unique slug, series `A001`–`Z001`, `ultimo_correlativo`, `activo`,
  `configuracion_json`, `cupones_activos`, plan expiry, and subscription state.
- Business entities with `tenant_id`: administrators, customers, categories, products,
  orders, receipts, coupons, coupon uses, and accessibility preferences.
- Composite foreign keys per store, required `pedido_items.tenant_id`,
  global email and employee-code uniqueness through generated virtual columns,
  and views with `SQL SECURITY INVOKER`.
- `series_historial` keeps used series after a store is deleted.
  `purgas_archivos` is the image cleanup queue.
  Both survive on purpose and have no foreign key to `tenants`.
- Reports count sales with a receipt issued when the order is confirmed
  in the same transaction. That rule stays and is covered by tests.

Column and relation detail is in the versioned snapshot
[`database/schema_multitenant.sql`](../database/schema_multitenant.sql).
Demo data (two fictional stores and accounts) is in
[`database/libaas_upn.sql`](../database/libaas_upn.sql).

## Migration history [Historical]

| # | File | Change |
| --- | --- | --- |
| 0 | `01_schema_inicial.sql` | Sanitized initial schema restore; DDL only, no personal data |
| 1 | `02_migracion_multitenant.sql` | `tenants` table, `tenant_id`, composite indexes, filtered views |
| 2 | `03_migracion_semana_2b.sql` | `activo` on administrators and `tenant_id` on preferences |
| 3 | `04_migracion_semana_3a.sql` | `cupones_activos`, delivery mode, coupon on order, per-store uses |
| 4 | `05_migracion_semana_3b.sql` | Expiry and subscription, `permisos_soporte`, `auditoria_soporte` |
| 5 | `06_reparacion_integridad.sql` | Request hash, historical snapshots, consumed series, purge queue |
| 6 | `07_integridad_multitenant.sql` | Composite integrity, global uniqueness, `INVOKER` views |

Migration 07 checks invalid relations and global duplicates before it changes
the schema. It does not delete or silently fix data.
MySQL has no transactional rollback for DDL, so back up the database first
and make the script resumable.

The individual migration files from the earlier project are not in this
clean repository. For a new install use the snapshot
`database/schema_multitenant.sql`. Do not import migrations `02`–`07`
on top of a new base.

## New install

```bash
cp .env.example .env
# Set DB_PASSWORD and DB_ROOT_PASSWORD in .env first.
docker compose up -d db
docker exec -i libaas-upn-mysql \
  sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot libaas_upn' \
  < database/libaas_upn.sql
docker compose up -d --build app
curl http://localhost:8080/LibaaS/health
```

On Windows with PowerShell:

```powershell
Copy-Item .env.example .env
.\scripts\Initialize-LibaaS.ps1 -Demo
docker compose up -d --build app
```

The initializer backs up before it migrates.
`-Demo` refuses a database that already holds stores.
To update an existing install, run it without that option.
The first SuperAdmin is provisioned with `libreria.util.Bootstrap` and the
`LIBAAS_SUPERADMIN_*` variables; an existing platform account is kept.
Demo accounts are in [GUIA_DEMO_AVANCE.md](GUIA_DEMO_AVANCE.md).

Manual import from phpMyAdmin: create an empty database with
`utf8mb4_unicode_ci`, import the snapshot, then the demo dump.

## Tests

Integration tests use `libaas_upn_test`, a separate schema that the app
user can access for tests. Explicit suite properties take precedence over
environment variables, so local config cannot point tests at the
development database. Backups and results stay in `database/private/`,
`target/`, and `Logs/`, all ignored by Git.

## Schema decisions in force

1. Platform SuperAdmin plus per-store administrators.
2. Independent receipt series and correlative per store.
3. Purchase only with a customer account; no fallback demo customer.
4. No ODS discounts; `pedidos.descuento` stays for its history.
5. Maximum 26 stores; series are not reused after a store is deleted.

## Origin of the initial schema [Historical]

The received backup came from MariaDB 11.8.8.
Three lines with the MariaDB-only collation `utf8mb4_uca1400_ai_ci` changed
to `utf8mb4_unicode_ci`, and version comments were dropped.
`enum`, `CHECK`, `DECIMAL`, and foreign keys stayed.
The raw dump is not versioned because it holds personal data and hashes.
The app user cannot change the schema: `DROP VIEW` returns a permission error.

The factual record of the local audit is summarized in
[02-bitacora-y-pruebas.md](02-bitacora-y-pruebas.md).
