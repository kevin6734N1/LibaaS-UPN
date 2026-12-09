# Try LibaaS-UPN local — demo guide

> This guide describes the fictional demo in this clean repository.
> Demo accounts use only `@demo.test` emails and one public demo password.
> Never reuse them outside a local demo.

Docker uses http://localhost:8080/LibaaS/ by default and MySQL on 3307.
If you keep an older `.env`, set `APP_PORT=8080`.
A new `-Demo` install has two fictional stores. An existing DB may hold
other accounts and series.

## Demo accounts

Public demo password: **`DemoLibaaS2026!`** (fictional data only).

| Role | Email | Code | Store |
| --- | --- | --- | --- |
| SuperAdmin | `superadmin@demo.test` | `SA-001` | platform |
| Administrator | `admin@demo-a.test` | `ADM-001` | `demo-a` |
| Administrator | `admin@demo-b.test` | `ADM-001` | `demo-b` |
| Seller | `vendedor@demo-a.test` | `VEN-001` | `demo-a` |
| Seller | `vendedor@demo-b.test` | `VEN-001` | `demo-b` |
| Customer | `cliente@demo.test` | — | `demo-a` and `demo-b` |

The SuperAdmin signs in from a store login (for example
`/LibaaS/demo-a/login.jsp`) with his email and code `SA-001`.
The system then redirects him to the global panel `/LibaaS/superadmin.jsp`.

## 1. Start the project

Open Docker Desktop and wait for the Linux engine. On Windows PowerShell:

```powershell
Copy-Item .env.example .env
# Set DB_PASSWORD and DB_ROOT_PASSWORD in .env first.
.\scripts\Initialize-LibaaS.ps1 -Demo
docker compose up -d --build app
Invoke-RestMethod http://localhost:8080/LibaaS/health
```

On Linux/macOS:

```bash
cp .env.example .env
docker compose up -d db
docker exec -i libaas-upn-mysql \
  sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot libaas_upn' \
  < database/libaas_upn.sql
docker compose up -d --build app
curl http://localhost:8080/LibaaS/health
```

`/health` must return `status: UP`, `database: OK`, and writable storage.
Stores: http://localhost:8080/LibaaS/demo-a/ and
http://localhost:8080/LibaaS/demo-b/.
Store sign-up: http://localhost:8080/LibaaS/registro-tienda.jsp

## 2. Enter the panels

1. Sign in as the `demo-a` owner. Review Dashboard, Products, Customers,
   Staff, Coupons, My Plan, Support, and Configuration.
2. In Products, create a product with name, category, price, and stock.
   Pick a valid JPG/PNG image up to 5 MB, or drag the file into the box.
3. In Configuration, change name, colors, logo, and delivery. Save and open
   View store to see the result.
4. In My Plan and Support you see the plan, quotas, expiry, and available
   SuperAdmins. A support grant lasts one hour. Revoking it blocks access at once.
5. Sign in as a seller and confirm he manages products/orders/customers
   and gets 403 on reports, plan, staff, configuration, and support.

SuperAdmin review for class:

1. Sign in as platform SuperAdmin.
2. Open Aggregate Reports (`/LibaaS/superadmin-reportes.jsp`).
   "Real data" shows all stores. "Class demo" shows fictional charts.
3. Open Stores (`/LibaaS/superadmin-librerias.jsp`). Use search and filters.
   "Create store" goes to sign-up and returns to the list with the session kept.
4. "Deactivate" keeps data, cancels scheduled closure, and revokes support.
   "Reactivate" appears under Deactivated and does not renew the plan.
   Test the cycle on a fictional store; sign-up consumes a new series.

## 3. Buy and download a receipt

Keep the owner signed in in the normal window. Open a private window for the buyer.

1. In the private window, enter `demo-a` as `cliente@demo.test`.
2. Add products to the cart. `demo-a` offers delivery; `demo-b` offers pickup.
3. In the demo dump, two packs of S/ 25 add up to **S/ 50**, with free delivery.
   One unit pays S/ 10 shipping. In another base, create a fictional
   S/ 25 product to repeat the example.
4. If this buyer has not used coupon `DEMO5` yet, apply it to S/ 50:
   discount S/ 5 and total **S/ 45**, with free shipping kept.
   Each customer uses it once. Cancelling a pending order returns the use.
5. Pick a simulated payment and place the order. In My orders it stays
   PENDING and stock is already decremented.
6. Back in the owner window, open Orders and confirm payment.
   The receipt uses that store's series and next correlative
   (`A001` for `demo-a`, `B001` for `demo-b` in the demo dump).
7. From the buyer's My orders, open the PDF. The owner panel also links the PDF.
8. To test cancellation, create another order and cancel it while pending:
   stock comes back. A confirmed order allows neither cancel nor pending.

Receipts are internal and payment is simulated.
There is no SUNAT integration and no real charge.

## 4. Check two stores in one browser

1. In the same private window, open `demo-a` and `demo-b` in two tabs.
2. Sign in as `cliente@demo.test` in each one.
3. Add products in `demo-a`: the `demo-b` cart must stay independent.
4. Check My orders in each store. Change a `demo-a` PDF URL to `demo-b`:
   it must return 404, not another store's receipt.
5. Sign out in `demo-b`: `demo-a` keeps its session.
6. Try the color-vision selector in the catalog.
   The buyer preference is saved in his account for that store.

## 5. Repeat the automated tests

Integration tests need MySQL running and the `libaas_upn_test` schema.
The initializer backs up any existing schema before it applies changes.

```powershell
.\scripts\Initialize-LibaaS.ps1 -DbName libaas_upn_test -SeedTestShops
.\mvnw.cmd test
node --test test/js/*.test.cjs test/infra/*.test.cjs
```

For HTTP demo flows with fictional data (demo environment only):

```powershell
.\scripts\Prepare-Demo.ps1 -Restock
.\scripts\Test-Demo.ps1
```

`-Restock` resets the six sample products to 20 units and their demo prices.
Without it, stock stays as it is. Running these scripts modifies demo stores.
Evidence goes to `target/demo-http-checks.json` and `target/demo-recibo.pdf`.
Files under `target/` are local results, ignored by Git.

## 6. Redeploy your changes

```powershell
.\mvnw.cmd package
docker compose up -d --build app
Invoke-RestMethod http://localhost:8080/LibaaS/health
```

MySQL uses volume `libaas_upn_mysql_data`.
Images use volume `libaas_upn_uploads`. An uploaded image must stay
reachable after you recreate the app container.

Stop with `docker compose stop`.
Back up the DB manually with `.\deploy\aws\scripts\backup_mysql.ps1`;
the backup lands in `database/private`, ignored by Git.
Images need their own backup.

## 7. Install on an empty base

With `.env` set and Docker running:

```powershell
.\scripts\Initialize-LibaaS.ps1
docker compose up -d --build app
```

An empty base has no stores and no required buyers.
Create stores at `/registro-tienda.jsp`.
Provision the first SuperAdmin explicitly with `libreria.util.Bootstrap`,
setting `LIBAAS_SUPERADMIN_PASSWORD` (minimum 12 characters),
`LIBAAS_SUPERADMIN_EMAIL`, and `LIBAAS_SUPERADMIN_CODE`.
The command keeps an existing SuperAdmin.

```powershell
$env:LIBAAS_SUPERADMIN_PASSWORD = Read-Host 'Initial platform password' -MaskInput
docker exec -e LIBAAS_SUPERADMIN_PASSWORD libaas-upn-app `
  java -cp '/usr/local/tomcat/webapps/LibaaS/WEB-INF/classes:/usr/local/tomcat/webapps/LibaaS/WEB-INF/lib/*' `
  libreria.util.Bootstrap
Remove-Item Env:\LIBAAS_SUPERADMIN_PASSWORD
```

Sample stores come from `Initialize-LibaaS.ps1 -Demo` or `Prepare-Demo.ps1`.
The first refuses a base that already holds stores.

## Roadmap state

The local core has executed evidence from the earlier project (see
[02-bitacora-y-pruebas.md](02-bitacora-y-pruebas.md)).
That is not a full final project: your own HTTPS, a 30-minute load test
on the target, periodic backups, and a stop/start rehearsal on the target
instances still depend on your real environment.
