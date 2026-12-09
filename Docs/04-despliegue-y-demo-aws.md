# 04 — Deploy and demo on AWS (reference)

Reference operation for the course deploy pattern: two EC2 instances,
one for the app and one for MySQL, with nginx as the only entry point.
This clean version uses generic values only.
It holds no account IDs, instance IDs, private addresses, snapshot IDs,
public addresses, or secret file contents from any real deploy.
Replace every `<...>` value with your own before you run a command.

> The files in `deploy/aws/` are a reference. Local development uses the
> root `docker-compose.yml`. Do not copy production secrets into this repo.

## Reference layout

| Role | Service | Notes |
| --- | --- | --- |
| App EC2 | `app` + `proxy` | Tomcat 11 inside; nginx `1.27-alpine` publishes 80/443 |
| DB EC2 | `db` | MySQL 8.4 in its own instance, on a private network |

Files:

```text
deploy/aws/
├── docker-compose.app.yml     # app + nginx proxy (app EC2)
├── docker-compose.db.yml      # MySQL (DB EC2)
├── .env.template              # variable names only, no real values
├── mysql/my.cnf
├── nginx/nginx.conf
├── nginx/conf.d/libaas.conf   # 80 and 443 server blocks
├── nginx/snippets/libaas-headers.conf
├── nginx/snippets/libaas-proxy.conf
└── scripts/                   # start, stop, backup, restore
```

Security shape for your own deploy:

- App security group: 80/443 public for the demo; SSH only from your IP (`/32`).
- DB security group: 3306 only from the app security group; SSH only from your IP.
- No elastic IP by default: the public address changes on each start.
  Read it from the cloud API before you connect by SSH.
- Secrets live outside the repo, in a private file with mode `600`,
  for example `~/libaas-secrets/app.env` on each instance.
  Start from `deploy/aws/.env.template` and fill values there.
- Never print, commit, or paste the contents of that file.

## How the app runs on the app instance

The production Compose file is `deploy/aws/docker-compose.app.yml`,
not the root `docker-compose.yml`. The root file publishes Tomcat on the
host for local work. The AWS file publishes only nginx; Tomcat stays internal.

```bash
cd ~/LibaaS/deploy/aws
docker compose -f docker-compose.app.yml --env-file ~/libaas-secrets/app.env up -d
```

This starts `libaas-app-prod` (Tomcat on 8080, not published) and
`libaas-proxy-prod` (nginx on 80/443, the single entry point).
Build the WAR locally and copy it to the instance. Do not rebuild the
image on a small instance; the build step can exhaust its RAM.

Always start with the AWS Compose file. It declares `UPLOADS_DIR` and the
persistent volume mount. Without them, uploads land in the container layer
and disappear when you recreate the container.

## nginx reference [Verified — code]

- `location /` redirects to `/LibaaS/`.
- `location /LibaaS/` proxies to `app:8080` with `X-Forwarded-*` headers
  and long read/send timeouts for heavy PDF generation.
- `location /health` proxies to `/LibaaS/health` and disables access logs.
  It also answers over HTTP so the healthcheck and the runbook can use it.
- Port 80 is **not** redirected to 443. The demo tunnel speaks HTTP to
  this container; a global redirect would break it with a self-signed cert.
- Port 443 serves a self-signed demo certificate
  (`/etc/nginx/certs/libaas.crt` and `.key`, key with mode `600`,
  outside the repo) and adds HSTS.
- Shared headers: `X-Frame-Options`, `X-Content-Type-Options`,
  `X-XSS-Protection`, `Referrer-Policy`, and a `Content-Security-Policy`
  that keeps `'unsafe-inline'` for the legacy JSP inline scripts/styles.

## Demo runbook (generic)

Keep a snapshot habit: take a fresh snapshot of each volume before the demo
window and label it with the date. Snapshot IDs are yours to record in
your private notes, never in this repo.

### Phase 0 — backup

Create a snapshot of the app and DB volumes. Label it `pre-demo` with the date.

### Phase 1 — start

Start both instances, read the new public address of the app instance,
connect by SSH, start the Compose stack, and check health:

```bash
aws ec2 start-instances --region <REGION> \
  --instance-ids <APP_INSTANCE_ID> <DB_INSTANCE_ID>
aws ec2 describe-instances --region <REGION> \
  --instance-ids <APP_INSTANCE_ID> <DB_INSTANCE_ID> \
  --query 'Reservations[].Instances[].[InstanceId,State.Name,PublicIpAddress,PrivateIpAddress]' \
  --output table
ssh -i <YOUR_KEY.pem> ec2-user@<APP_PUBLIC_IP>
cd ~/LibaaS/deploy/aws
# start_services.sh uses nc for the DB check.
command -v nc || sudo dnf install -y nmap-ncat
bash scripts/stop_services.sh app
bash scripts/start_services.sh app
curl -s http://localhost/health
```

Tomcat takes 20–40 seconds to start. Confirm `/health` returns
`status: UP`, `database: OK`, and `storage.writable: true`.

Check the uploads config from the app instance:

```bash
docker compose -f docker-compose.app.yml --env-file ~/libaas-secrets/app.env \
  exec -T app printenv UPLOADS_DIR
docker inspect --format '{{json .Mounts}}' libaas-app-prod
```

`UPLOADS_DIR` must print `/var/lib/libaas/uploads`. The mount must use that
path as source and destination, with read-write enabled.

### Phase 1.5 — direct HTTPS (demo certificate)

A self-signed certificate (365 days) for the demo only.
Generate it on the instance, keep the key at mode `600` outside the repo,
point `NGINX_CERTS_DIR` at that folder in the private env file,
then recreate the proxy:

```bash
sudo mkdir -p ~/libaas-secrets/nginx
sudo openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout ~/libaas-secrets/nginx/libaas.key \
  -out ~/libaas-secrets/nginx/libaas.crt \
  -subj "/CN=libaas-demo" -addext "subjectAltName=DNS:localhost"
sudo chmod 600 ~/libaas-secrets/nginx/libaas.key
cd ~/LibaaS/deploy/aws
docker compose -f docker-compose.app.yml --env-file ~/libaas-secrets/app.env up -d --no-build
docker exec libaas-proxy-prod nginx -t
curl -skI https://localhost/LibaaS/login.jsp
```

Build the WAR locally (`.\mvnw.cmd package -DskipTests`), copy it into the
running app container, and restart the container. Do not rebuild the
image on the small instance.

> **Warning:** if you recreate the app container from the image without
> copying the new WAR, you lose `META-INF/context.xml` and with it
> `SameSite=Lax`. Copy the WAR after every recreate that uses the old image.

Port 80 does not redirect to 443. With `Secure=true` on the session cookie,
direct HTTP access no longer keeps a session; use the tunnel or 443 for the demo.
`/health` stays on HTTP for the healthcheck and the runbook.

Verified result shape (from the earlier demo, redo it on yours):
`nginx -t` OK; `https://<IP>/LibaaS/login.jsp` returns 200 with HSTS, CSP, and
`Set-Cookie: JSESSIONID=...; Secure; HttpOnly; SameSite=Lax`;
`http://<IP>/health` returns 200.
Tomcat 11 ignores `<same-site>` in `web.xml`, so `SameSite=Lax` comes from
`WebContent/META-INF/context.xml` with `<CookieProcessor sameSiteCookies="lax"/>`.

### Phase 2 — tunnel (optional public demo URL)

An HTTPS tunnel (for example Cloudflare Quick Tunnel) gives a temporary
public URL with no DNS setup:

```bash
setsid nohup ~/cloudflared tunnel --url http://localhost:80 --no-autoupdate \
  > ~/cloudflared.log 2>&1 < /dev/null &
grep -oE "https://[a-z0-9-]+\.trycloudflare\.com" ~/cloudflared.log | head -1
```

The URL changes on each restart and takes about 30 seconds to resolve.
Do not share it before you verify it.

### Phase 3 — verify from outside AWS

`curl` to `/health`, `/LibaaS/login.jsp`, `/LibaaS/demo-a/`, and
`/LibaaS/demo-b/`. Walk the browser flow with the accounts in
[GUIA_DEMO_AVANCE.md](GUIA_DEMO_AVANCE.md): staff login, customer login,
cart, order, confirmation, PDF, and the other store.

### Phase 4 — shutdown

Stop the tunnel, stop the containers (`stop -t 15`), then stop the instances:

```bash
aws ec2 stop-instances --region <REGION> \
  --instance-ids <APP_INSTANCE_ID> <DB_INSTANCE_ID>
```

Stop the containers first so Tomcat and MySQL close cleanly, not by force.

## Updates with Git

The app instance clone is the source of truth on the instance.
Use a read-only deploy key kept outside the repo (private folder, mode `600`).

```bash
git -C ~/LibaaS pull --ff-only
cd ~/LibaaS/deploy/aws
bash scripts/stop_services.sh app
bash scripts/start_services.sh app
curl -s http://localhost/health
```

Rules:

- `--ff-only`: the instance never creates merges. If `pull` fails, stop
  and investigate the divergence before you force anything.
- Edit nothing by hand inside the clone. Instance-only files (credentials,
  certificates, helper scripts) live outside it.
- The `Dockerfile` memory limits for the builder live in the repo.
  Local patches on the instance are not needed.
- Real variables live in the private env file, not in `deploy/aws/`.
- If the pull brings database changes, read [DB.md](DB.md) and apply the
  migrations before you restart the app.

## Backups and restore

Scripts live in `deploy/aws/scripts/`:

| Script | Use |
| --- | --- |
| `backup_mysql.sh` / `backup_mysql.ps1` | Dump MySQL to a backup folder; checks exit code and size |
| `restore_mysql.sh` | Restore a dump on the DB instance |
| `restore_test.sh` | Rehearse a restore against an isolated test schema |
| `start_services.sh` / `stop_services.sh` | Start or stop the stack by role (`app` or `db`) |

Backups go to a private folder outside Git. Images under `UPLOADS_DIR`
need their own backup; a database dump alone does not save them.
Rehearse a restore on an isolated schema before you trust a backup.
The earlier project rehearsed a restore and kept an off-instance copy;
redo that rehearsal on your own instances and record only dates and
outcomes here, never paths with private names or account data.

## Limits and pending items

- Cloudflare Quick Tunnel gives HTTPS with a random subdomain, about
  200 concurrent connections, no SSE, and no availability guarantee.
- Load numbers from the earlier project come from a local copy, not from
  the EC2 instances. Session timings there are single-user.
- Store sign-up stays open, so a visitor could create a tenant during the demo window.
- Direct 443 with a self-signed certificate mitigates R1 for a demo only.
  Real data needs a public certificate.
- Still to verify on your account: your own TLS certificate, external image
  backup, an extra backup before shutdown, and a final start/stop rehearsal.

## JDBC TLS to MySQL (Issue I5)

The app sets the MySQL TLS mode with `DB_SSL_MODE` (or Java property `db.sslMode`).

- `PREFERRED` (default): try TLS, but allow a plain connection if TLS is unavailable.
- `REQUIRED`: require TLS, without verifying the server identity.
- `VERIFY_CA`: require TLS and verify the certificate chain.
- `VERIFY_IDENTITY`: require TLS and verify the chain and the server identity.

The JDBC URL no longer sets `useSSL=false`. `allowPublicKeyRetrieval=true`
stays for compatibility with the existing authentication.

**Pending risk:** the default `PREFERRED` does not guarantee encrypted traffic.
The private security group on port 3306 limits who can connect;
it does not replace TLS and does not remove interception risk inside the network.

Historical verification (22/11/2026, earlier project): after a WAR copy to the
app instance, real app sessions negotiated TLS (TLSv1.3) and the counters moved
with the health requests. Before that copy, the deployed WAR still carried the
old setting and sessions stayed plain. Lesson: verify the deployed artifact,
not only the repository source. Certificate chain verification with your own
CA and a formal risk acceptance were still pending at that time.
