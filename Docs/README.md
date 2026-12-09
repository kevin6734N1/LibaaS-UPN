# Docs — LibaaS-UPN

This folder holds the project documentation for the clean LibaaS-UPN repository.

LibaaS-UPN is an academic multi-tenant SaaS prototype for independent bookstores.
One web application serves many stores. The URL segment `/LibaaS/{slug}/` selects the store.

This documentation is a clean rewrite. It comes from the earlier LibaaS documentation.
It keeps the useful technical content. It removes all real configuration values.
It does not include passwords, private addresses, instance IDs, account IDs, snapshot IDs, real names, or local paths.
Only public demo values stay in the documents. The demo password is public and is for demo data only.

## Index

| Document | Content |
| --- | --- |
| [00-estado-actual.md](00-estado-actual.md) | What the system is today, stack, inventory, executed evidence, AWS reference state, and open risks |
| [01-arquitectura-y-codigo.md](01-arquitectura-y-codigo.md) | Real structure, current schema (15 tables), DAO layer, servlets, filters, authentication, frontend, and configuration |
| [02-bitacora-y-pruebas.md](02-bitacora-y-pruebas.md) | Deliverables by week, test results table, and core repairs |
| [03-entorno-y-frontend.md](03-entorno-y-frontend.md) | Ports, Tomcat/VS Code notes, admin menu, store logo, and accessibility |
| [04-despliegue-y-demo-aws.md](04-despliegue-y-demo-aws.md) | Generic AWS reference deploy, nginx proxy, demo runbook, backups, and JDBC TLS note |
| [DB.md](DB.md) | Database location in this repository, current schema, migration history, and new install |
| [GUIA_DEMO_AVANCE.md](GUIA_DEMO_AVANCE.md) | Fictional demo accounts, demo steps, and repeatable commands |

## Repository structure

```text
LibaaS-UPN/
├── README.md                 # repo cover, quick start, and config table
├── .gitignore / .dockerignore
├── .env.example              # template with no secrets
├── Dockerfile / docker-compose.yml
├── pom.xml / mvnw / mvnw.cmd
├── src/                      # Java: dao, filtros, models, servlets, util
├── test/                     # JUnit, real MySQL tests, JS and infra tests
├── WebContent/               # JSP, JSPF, css, js, images, WEB-INF
├── database/                 # demo dump and schema-only snapshot
├── deploy/aws/               # reference nginx, Compose files, and backup scripts
├── scripts/                  # PowerShell init and check scripts
└── Docs/                     # this documentation
```

`Dockerfile`, `docker-compose.yml`, `pom.xml`, `.mvn`, and the wrappers stay in the root.
Docker and Maven read them from there.

No secrets, `.env` files, builds, logs, private backups, or personal IDE settings belong in Git.
See [AGENTS.md](AGENTS.md) for the review rules in this clean version.

## Evidence labels

- **[Verified — code]**: direct reading of Java, JSP, and config files in this repository.
- **[Verified — DB]**: checked against MySQL 8.4 in isolated test schemas.
- **[Verified — executed]**: HTTP request, test, or command run and recorded.
- **[Inferred]**: deduction with no full execution.
- **[Historical]**: result from the earlier LibaaS project. The clean repository does not repeat that run.

Local builds and tests have executed evidence in the earlier project.
Test counts appear once, by milestone, in [02-bitacora-y-pruebas.md](02-bitacora-y-pruebas.md).
Do not treat historical AWS sessions as proof for a new account or new instances.
