# 03 — Local environment, Tomcat, and frontend

## Ports [Verified — code]

| Service | Port | Use |
| --- | ---: | --- |
| Docker app / local Tomcat | 8080 | Default of `APP_PORT` and the local Connector |
| MySQL on the host | 3307 | Default of `DB_PORT` in `.env` |
| MySQL inside Compose | 3306 | Service name `db` on the internal network |

Docker and a local Tomcat cannot listen on the same host port at the same time.
If 8080 is busy, stop the other service or change `APP_PORT` in `.env`.
Accounts and data depend on the configured database, not on the port.

Earlier local experiments used other ports (8081, 8082, 8085, 3309).
They are history. They do not change the current defaults above.

## Default way: Docker

```bash
cp .env.example .env        # set your own DB_PASSWORD and DB_ROOT_PASSWORD
docker compose up -d db
docker exec -i libaas-upn-mysql \
  sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot libaas_upn' \
  < database/libaas_upn.sql
docker compose up -d --build app
curl http://localhost:8080/LibaaS/health
```

On Windows with PowerShell, the initializer runs steps 2 and 3 for you:

```powershell
Copy-Item .env.example .env
.\scripts\Initialize-LibaaS.ps1 -Demo
docker compose up -d --build app
```

Open http://localhost:8080/LibaaS/ and you enter demo store `demo-a`.
To restart from zero, delete containers and volumes: `docker compose down -v`.

> The dump does not create the database. It imports into the database that
> Docker Compose creates from `DB_NAME`. If you change that name in `.env`,
> use the same name when you import.

## Native way: Tomcat on the host [Verified — code]

Alternative requirements: JDK 21, Maven 3.9, Tomcat 11, MySQL 8.4.
Build the WAR with `.\mvnw.cmd package` (or `./mvnw package`) and deploy it
to Tomcat under the context name `LibaaS`.

Points to keep in mind:

- The app reads database config from environment variables first.
  Export `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` for the Tomcat process,
  or pass them as Java system properties (`db.host`, `db.port`, `db.name`, `db.user`, `db.password`).
- Keep passwords out of Git and out of process arguments where you can.
  A local `.env` file works with Docker Compose. For a host Tomcat, use your
  operating system environment or a private properties file outside the repository.
- Image uploads go to `UPLOADS_DIR`. Point it at a folder that survives redeploys.
- Daily use: deploy with the server tool, open `/LibaaS/demo-a/` on the effective
  port, redeploy after code changes, and undeploy only to remove the app.

If an editor marks an OpenPDF class as unresolved, import the project from
`pom.xml`, reload the window, and wait for the Java import to finish.

## Dashboard and navigation [Verified — code]

One menu lives in `WEB-INF/jspf/admin-sidebar.jspf` with common styles in `css/admin.css`.

- Administrator: the nine management sections, View store, and Sign out.
- Seller: Dashboard, Orders, Products, Customers, View store, and Sign out.
- SuperAdmin: global options, with Coupons in read-only audit mode and
  Aggregate Reports pointing to the platform panel.

Orders always opens `admin-pedidos.jsp`. The active section carries
`aria-current="page"`. On small screens the menu sits over the content,
and tables scroll horizontally. Loading indicators replace fictional figures
until real data arrives.

## Logo and accessibility [Verified — code]

`TenantBranding` resolves the store logo, validates the path, and uses the
default logo if the path is missing or belongs to another store.

Color-vision adaptations change the `style.css` variables (`--azul`, `--azul-dark`,
`--amarillo`, among others). They do not use filters or images.
The selector applies the change at once, even if local storage or server save fails.
"Normal" removes the classes and restores the store theme.
Stylesheets and scripts carry a version in the path to refresh the cache on reload.

Manual check: open the `demo-a` home page, hard-refresh (Ctrl+F5), toggle
Protanopia, Deuteranopia, Tritanopia, and Normal, then visit login, sign-up,
cart, and orders and confirm that the preference stays.
Other modes and a full navigation pass with the preference on remain extra
manual reviews. Not all browsers and devices were certified.
