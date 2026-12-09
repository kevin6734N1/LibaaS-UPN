# 00 — Current state of LibaaS-UPN

LibaaS-UPN is a Java/JSP multi-tenant monolith with a shared MySQL schema.
Each bookstore is identified by the segment `/LibaaS/{slug}/`.
Buyers, administrators, sellers, catalog, and orders are isolated by `tenant_id`.
The SuperAdmin operates the platform. The SuperAdmin sees private store data
only with a temporary support permission granted by the store owner.

> Scope: academic course prototype. Payment is simulated. Receipts are internal, not tax documents.
> There is no payment gateway and no electronic invoicing. Do not use it for real production data.

## Stack and build [Verified — code]

| Item | State |
| --- | --- |
| Language | JDK 21 at runtime; Java 17 bytecode (`maven.compiler.release`) |
| Web | Jakarta Servlet 6.0, JSP 3.1; Apache Tomcat 11 |
| Database | MySQL 8.4; image `mysql:8.4` |
| JDBC | MySQL Connector/J 8.4.0, included in the WAR |
| Other libs | HikariCP 5.1.0 pool, jBCrypt 0.4, OpenPDF 1.3.40 |
| Build | `pom.xml`, Maven Wrapper, multi-stage `Dockerfile` |
| Tests | JUnit 5, AssertJ, Mockito, real MySQL, Node `--test` |
| Orchestration | Docker Compose (`db` + `app`) |

## Code inventory [Verified — code]

In this clean repository:

- 62 Java files in `src/` (11 DAO counting the stock exception, 18 servlets plus 1 DTO,
  11 models, 4 filters, 17 utilities).
- 19 JSP pages in `WebContent/`, plus shared fragments in `WEB-INF/jspf/`.
- 56 Java test files and 4 Node test files.
- 15 tables and 3 views in the schema.

The admin menu, per-store theme, and logo are shared code. There is no JSP copy per store.
Detail is in [01-arquitectura-y-codigo.md](01-arquitectura-y-codigo.md) and [DB.md](DB.md).

## Current features

- Store sign-up from the public registration page and from SuperAdmin,
  with a fiscal series assigned by creation order.
- Isolation by slug, with independent session and cart per store.
  Roles: `SUPERADMIN`, `ADMIN`, `VENDEDOR`, and customer.
- Catalog, stock, cart with server-authoritative price, delivery and pickup,
  per-store coupons, and simulated payment.
- Internal PDF receipts with per-store series and correlative.
  PDF reports per store and global aggregates with no per-store breakdown.
- 30-day plans with quotas (`BASICO`, `PLUS`, `MAX`), renewal, scheduled purge,
  and recoverable store suspension.
- Temporary one-hour support access, revocable and audited.
  The SuperAdmin cannot grant support to himself.
- Theme and logo customization, color-vision accessibility selector,
  and image uploads stored outside the WAR.

## Executed evidence [Historical]

The full table by milestone is in [02-bitacora-y-pruebas.md](02-bitacora-y-pruebas.md).
The highest earlier record is **332 Java tests and 24 Node tests**
(run F8, 03/12/2026), with no failures, errors, or skips.
It includes real MySQL, controller mocks, and JSP expression evaluation with attack text.

A later connection-pool cycle recorded **352 Java tests** in green (05/12/2026).
That cycle is summarized at the end of the log document.

Historical functional checks recorded 34 HTTP checks.
A separate load suite on an isolated local copy recorded 0% errors with 5 users
and p95 of 65 ms. It did not run on AWS instances.

The clean repository keeps the same tests. This documentation pass did not re-run them.
Run the suites yourself before you cite numbers for this repository.

## AWS reference state [Historical]

`deploy/aws/` keeps the reference configuration from the earlier course deploy:
nginx as reverse proxy, Compose files split by role, and backup scripts.
The earlier project ran a demo on two EC2 instances behind an HTTPS tunnel
and verified health, logins, cart, order, confirmation, PDF, tenant isolation,
and image persistence. That session is summarized, with no private values,
in [04-despliegue-y-demo-aws.md](04-despliegue-y-demo-aws.md).

**Open critical risk (R1):** the nginx proxy listens on HTTP and HTTPS.
The public demo relied on an external tunnel for TLS. A self-signed demo
certificate on port 443 does not protect real data.
Do not expose real data without a proper public certificate.

Still open: verified off-instance backups, cloud restore rehearsal,
load measurement on the target instances, and a full accessibility and CSRF/CSP review.

## Risk management [Historical]

The earlier T3 report formalized ten risks under ISO/IEC 27001:2022 with an IPRC matrix.
The only critical risk was unencrypted traffic (R1).
High risks were data loss with unverified recovery (R2) and admin access compromise (R3).
Medium risks covered cross-tenant leak, CSRF/XSS, saturation, patching,
personal data protection, cost overrun, and denial of service.

Those reports are not part of this clean repository.
Treat them as history, not as a current guarantee.

## Verdict

The local core has executed evidence in the earlier project.
Validation is **technical**: there are no tests with real bookstores and no user results.
The deploy pattern serves for an academic demo with fictional data.
HTTPS of your own, a final budget, external backups, and recovery must be checked
against your real account before any infrastructure change.
