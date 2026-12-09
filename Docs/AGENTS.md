# AGENTS.md — Repository rules

## Goal

Keep in Git only reviewed changes that the project needs and that are safe to share.
A file in the working folder is not approved for versioning by itself.

## Before you prepare changes

1. Run `git status --short` and check the current branch before you start.
2. Inspect your own changes with `git diff`. Review each untracked file on its own.
   Do not assume a file belongs to the task only because it appeared during the task.
3. Check that no credentials, personal data, real databases, backups, temp files, logs,
   build outputs, or machine-specific config enter the change.
4. Confirm the destination of each file with `git check-ignore -v <path>` and its tracking state.
   If you doubt the purpose or content of a file, do not add it. Ask for confirmation.

## What may be versioned

- Maintainable source code, tests, project SQL migrations, current documentation,
  and shared config needed to build, test, or deploy.
- Config templates with no secrets, such as `.env.example` and `deploy/aws/.env.template`.
- Generated files only when they are an intentional, reviewed deliverable.
  State their purpose when you stage them.

## What must not be versioned

- `.env`, passwords, tokens, private keys, credentials, or local config with real values.
- Database backups or dumps, customer data, private uploads, and other real-install data.
- `target/`, `build/`, `bin/`, logs, temp results, caches, Office lock files (`~$*`),
  and local system metadata (`desktop.ini`).
- Personal IDE settings, locally downloaded tools, Docker overrides, and work files
  that are not part of the product.
- Reports, documents, or scripts made for one task, unless the team decides to keep them.

If a needed artifact is ignored, do not remove or widen an exception until you check
that it holds no secrets, private data, or regenerable content.
Use a narrow, path-specific exception only after you validate its purpose.

## Staging and review rules

- Do not use `git add .` or `git add -A`. Add concrete, reviewed paths, for example
  `git add README.md src/...`.
- Before any commit, check `git diff --cached --stat` and `git diff --cached`.
  Verify that the staged area holds no unrelated files or sensitive content.
- Do not delete, overwrite, restore, move, or stage another person's prior changes.
  If the start state already holds modified or untracked files, keep them and do not
  include them unless they belong directly to the requested change.
- Do not push, publish, or deploy without explicit authorization.
- Keep `.gitignore` specific. Do not ignore whole file types when the project needs
  to version some of them (for example SQL migrations, templates, or documentation).

## Project conventions

- Docker publishes HTTP on port 8080 by default. The host value is `APP_PORT`.
  Tomcat listens on 8080 inside the container.
- MySQL publishes 3307 by default on the host. `.env` is local and must not be versioned.
  Use `.env.example` to document names and non-secret example values.
- Dated test measurements and documents are historical. Do not change their result or
  date when you update current instructions. State clearly what is current procedure
  and what is historical evidence.
