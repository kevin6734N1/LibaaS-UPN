# 02 — Log and tests

Deliverables by block and a single results table.
Counts stay with the milestone that produced them.
The highest run is the one cited as project state.

> All results below are historical from the earlier LibaaS project.
> This clean pass did not re-run the suites. Run them in this repository
> before you cite a number for LibaaS-UPN.

## Deliverables by week

| Block | Main deliverable |
| --- | --- |
| 1A | Local flow, DB diagnosis, Maven, TDD base, Docker/Compose, secrets, restart, and health |
| 1B | Server-authoritative price, end of anonymous purchase and ODS discounts, basic security, and reports |
| 2A | Multi-tenant migration, slug routing, accounts, roles, DAOs, and isolated views |
| 2B | Automatic store sign-up, sellers, plan quotas, decoupled uploads, and color-vision selector |
| 3A | Delivery and pickup, per-store coupons, simulated payment, transactional stock, and PDF receipts |
| 3B | 30-day plans, renewal and purge, authorized temporary support, and PDF reports |
| 4A | Complete local core, artifacts for two EC2 instances, and infrastructure estimate |
| 4B | Core regression, fixes, guide, and demo script |
| Extension | Real/demo global reports, store list and sign-up, recoverable suspension and reactivation |

## Results by milestone [Historical]

| Milestone | Java | Node | HTTP / other |
| --- | ---: | ---: | --- |
| Week 2A | 56 | — | Health and routes in Docker |
| Week 2B | 66 | — | — |
| Week 3A | 89 | — | — |
| Week 3B | 117 | — | — |
| Core repair | 172 | — | 34 HTTP checks |
| Frontend reviews | 178 / 182 / 188 | 12 | Navigation and selector reviewed |
| Copy for the group | 197 | 12 | Migration 07 applied twice |
| Week 4B audit | 208 | 18 | WAR with a single JDBC |
| SuperAdmin extension | 240 | **24** | 5 DAO tests with real MySQL |
| Warning cleanup (27/11/2026) | **331** | — | `clean test-compile` with no warnings |
| F8 run (03/12/2026) | **332** | **24** | `mvnw test` and `node --test` with real MySQL 8.4 in Docker |

Every row records 0 failures, 0 errors, and 0 skips.
The cloud script tests simulate commands: they do not test AWS.
The Java suite includes real SQL against a separate test schema and
JSP expression evaluation with attack text.
The 34 HTTP checks belong to the core repair review.
They were not repeated in the later audit.

The JMeter load test ran on an isolated local copy, not on EC2:
with 5 users it recorded 0% errors and p95 of 65 ms; the knee appears
between 10 and 25 users and saturation at 50, centered on order writes.

## Core repairs

Defects fixed, grouped by area. Each one has evidence in the
172-test milestone and the 34 HTTP checks.

| Area | Repair |
| --- | --- |
| Isolation | Filters also apply to `FORWARD`; session and cart per store; reports and receipts require ownership; one store cannot download another store's order |
| Transactions | Request id and hash for retries; lock for quota races; valid state transitions; customer sign-up recovers the generated key |
| Inventory | Stock decremented at creation and restored only when a pending order is cancelled; the order keeps historical product name and price |
| Frontend | No fallback demo data; names inserted safely; menu, icons, and navigation by role; rankings marked as historical |
| Operation | Persistent image volume with per-store folders; backup checks exit code and size; SQL time aligned with Java; idempotent close task |
| Accounts and secrets | Explicit initial SuperAdmin; fictional stores created through real endpoints; test properties take precedence over environment variables |

## Local evidence ignored by Git

Results go to `target/`, logs to `Logs/`, and backups to `database/private/`.
None of them is versioned. Demo screenshots and generated JSON/PDF reports
stay out of the repository by explicit decision.

## How to run the tests in this repository

Java tests use a separate database (`libaas_upn_test`) so they never touch development data:

```powershell
.\scripts\Initialize-LibaaS.ps1 -DbName libaas_upn_test -SeedTestShops
.\mvnw.cmd test
```

```bash
node --test test/js/*.test.cjs test/infra/*.test.cjs
```

Optional WAR check (exactly one JDBC driver in the package):

```powershell
.\mvnw.cmd package
.\scripts\Test-War.ps1
```

Optional HTTP demo checks (demo environment only; they modify demo data):

```powershell
.\scripts\Prepare-Demo.ps1 -Restock
.\scripts\Test-Demo.ps1
```

## 2026-12-05 · Connection cycle [Historical]

Run of the `conexiones-bd` cycle (requirements R-CONEX-01 to R-CONEX-04).
Earlier runs in this document are historical and are not repeated here.

| What | Result |
| --- | --- |
| Java suite | `mvnw test`: **352/352** green, 0 failures, 0 errors, 0 skips (~1:58 min) — 332 previous + 20 new from this cycle |
| New cycle tests | 20/20: single-connection writes, bounded waits, health-with-DB-down, timezone/pool/undeploy guards |
| Build with the fix | `docker compose up -d --build app` on the fix branch (9 files) |
| MySQL down | Health endpoint answers HTTP 503 with valid JSON in ~2 s (before the fix: 30 s pool wait, then a client timeout) |
| MySQL up | Health endpoint answers HTTP 200 with database OK |
| Pending | Load requirement measured against the real deploy once deployed. Local metrics do not show the real ceiling. |

The earlier JMeter run (5 users, 0% errors, p95 65 ms) belongs to the code
before this fix.
