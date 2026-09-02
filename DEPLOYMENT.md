# Deployment Guide: Database (Neon) + Backend (Render)

This document describes how `pos_system` is deployed for free, and how to
redeploy, update, or recover it if something breaks.

## Architecture

```
GitHub (main branch)
   │  push → auto-deploy
   ▼
Render (free web service, Docker)
   │  JDBC / SSL
   ▼
Neon (free serverless Postgres)
```

- **Backend:** Spring Boot 4.1 app, built into a Docker image and run on
  [Render](https://render.com)'s free web service tier.
- **Database:** [Neon](https://neon.tech) free-tier serverless Postgres.
- **Schema:** managed entirely by Liquibase, which runs automatically every
  time the app boots (`spring.liquibase.enabled: true` in
  `src/main/resources/application.yml`). There is no manual SQL step.

---

## 1. Database (Neon)

### What exists

| Item | Value |
|---|---|
| Neon project name | `pos_system` |
| Neon project ID | `soft-band-88767946` |
| Region | `aws-us-east-1` |
| Database name | `pos_system` |
| Owner role | `pos_system_owner` |
| Neon account | the Google account used to log into console.neon.tech (workspace `sornsoksamnang404@gmail.com`) |

### Where the credentials live

**They are intentionally not written down in this file or anywhere in git.**
The only two places they exist are:

1. The Neon Console → your project → **Connection Details** panel, where you
   can view or reset the password at any time.
2. Render's dashboard, as environment variables on the `pos-system-backend`
   service (see below) — Render stores these encrypted and never shows them
   in build logs.

If you ever need the connection string again: Neon Console → `pos_system`
project → **Connect** → copy the URI. It looks like:

```
postgresql://pos_system_owner:<password>@<host>-pooler.<region>.aws.neon.tech/pos_system?sslmode=require
```

Convert it to the JDBC form the app expects by adding the `jdbc:` prefix:

```
jdbc:postgresql://<host>-pooler.<region>.aws.neon.tech/pos_system?sslmode=require
```

### Tables

Created and versioned by Liquibase changelogs in
`src/main/resources/db/changelog/`:

- `brands`, `models`, `colors` — product taxonomy (brands seeded from
  `data/002_brands.csv`)
- `products`, `product_import_histories`
- `sales`, `sales_details`
- `databasechangelog`, `databasechangeloglock` — Liquibase's own bookkeeping,
  don't touch these by hand

### Free-tier characteristics

- **Storage cap:** 0.5 GB (plenty for dev/demo data).
- **Autosuspend:** the compute node suspends after ~5 minutes idle and
  resumes automatically on the next query (adds a few hundred ms to that
  first request). This is separate from Render's own idle behavior below.
- **No expiry** — unlike some free Postgres offers, a Neon free project does
  not get deleted after N days. It lasts as long as the Neon account does.
- **Branching:** Neon supports instant copy-on-write branches of the
  database. Useful for testing a risky migration before running it against
  the real data: create a branch in the console, point a local
  `SPRING_DATASOURCE_URL` at it, test, then discard the branch.

### If the Liquibase lock ever gets stuck

If a deploy is killed mid-migration, Liquibase's lock row can be left
`true`, and every subsequent boot will hang on `Waiting for changelog
lock....`. Fix it with:

```sql
UPDATE public.databasechangeloglock
SET locked = false, lockgranted = NULL, lockedby = NULL
WHERE id = 1;
```

Run this from the Neon Console SQL editor.

---

## 2. Backend (Render)

### What exists

| Item | Value |
|---|---|
| Service name | `pos-system-backend` |
| Service type | Web Service, Docker runtime, **free** plan |
| Region | Virginia (us-east) — chosen to sit close to the Neon `us-east-1` DB |
| Source | GitHub `sornsoksamnang/spring_pos`, branch `main`, auto-deploy on push |
| Build | `Dockerfile` at repo root (multi-stage Gradle build → JRE runtime) |
| Health check | `GET /v3/api-docs` (springdoc's OpenAPI JSON endpoint — returns 200 once the app is fully up) |
| Live URL | `https://pos-system-backend-gteh.onrender.com` |

### Environment variables set on the service

These live in Render's dashboard under the service → **Environment**, not in
git:

- `SPRING_DATASOURCE_URL` — the Neon JDBC URL (see §1)
- `SPRING_DATASOURCE_USERNAME` — `pos_system_owner`
- `SPRING_DATASOURCE_PASSWORD` — from Neon
- `PORT` — set automatically by Render; `application.yml` reads it via
  `server.port: ${PORT:8080}`

### How the app was made deployable

Three files at the repo root drive the deployment, all committed to `main`:

- **`Dockerfile`** — multi-stage build. Stage 1 compiles the app with
  Gradle on `eclipse-temurin:21-jdk-jammy`; stage 2 copies just the built
  jar onto the slim `eclipse-temurin:21-jre-jammy` runtime image.
- **`.dockerignore`** — keeps `.git`, `build/`, IDE files, and local H2
  database files out of the build context.
- **`render.yaml`** — a Render "Blueprint" file. Lets Render auto-detect the
  service config (Docker build, free plan, health check path) when you
  connect the repo via **New → Blueprint** in the dashboard, instead of
  filling in every field by hand. The three `SPRING_DATASOURCE_*` vars are
  declared with `sync: false`, meaning Render will prompt you to fill them
  in rather than storing real values in this file.

`application.yml` and `liquibase.properties` read the DB credentials from
environment variables (`${SPRING_DATASOURCE_URL:...}` etc.) with your local
dev values as fallback defaults, so local development is unaffected.

### Redeploying

Any push to `main` triggers an automatic redeploy — no manual step needed.
To redeploy the current commit without a new push (e.g. after changing an
env var), use **Manual Deploy → Deploy latest commit** in the Render
dashboard, or via the API:

```bash
curl -X POST "https://api.render.com/v1/services/<SERVICE_ID>/deploys" \
  -H "Authorization: Bearer <RENDER_API_KEY>" \
  -H "Content-Type: application/json" \
  --data '{"clearCache":"clear"}'
```

Get a Render API key from **Account Settings → API Keys** in the dashboard.

### Free-tier characteristics

- **Spins down after ~15 minutes idle.** The next request after that wakes
  it back up, which takes roughly 30-60 seconds (cold start: pull image,
  boot JVM, reconnect to Neon, run Liquibase's up-to-date check). This is
  normal Render free-tier behavior, not a bug.
- **750 free instance-hours/month**, shared across all your free services.
- No custom domains on the free web service plan (you get the
  `onrender.com` subdomain).

### Checking deploy status / logs

Dashboard → service → **Logs** tab for live/historical logs, or **Events**
tab for the deploy timeline. Via API:

```bash
# Latest deploy status
curl -s -H "Authorization: Bearer <RENDER_API_KEY>" \
  "https://api.render.com/v1/services/<SERVICE_ID>/deploys?limit=1"

# Build/runtime logs for a specific deploy
curl -s -H "Authorization: Bearer <RENDER_API_KEY>" \
  "https://api.render.com/v1/logs?ownerId=<OWNER_ID>&resource=<SERVICE_ID>&type=build&limit=100"
```

---

## 3. Known issues fixed during first deploy (for context)

Two pre-existing bugs surfaced the first time this was deployed and are now
fixed on `main`:

1. **`gradlew` had a hardcoded local JDK path** (`JAVA_HOME=/usr/lib/jvm/...`
   hand-edited into line 1 of the wrapper script). This broke the Docker
   build on any machine other than the original author's. Fixed by
   restoring the stock Gradle wrapper script.
2. **Schema/entity mismatch:** the `sales_details` table had a column named
   `amount_id` (a leftover copy-paste from the `_id` foreign key columns
   above it), while the `SaleDetail` entity mapped to `sole_amount`. Since
   `spring.jpa.hibernate.ddl-auto: validate` checks the schema against the
   entities on every boot, this crashed the app immediately on startup.
   Fixed with a Liquibase `renameColumn` migration
   (`005_rename_sales_details_amount_column.yml`) renaming it to
   `sale_amount`, matching the entity.

If the app ever fails to boot again with a `SchemaManagementException:
Schema validation: missing column [...]`, it means an entity's `@Column`
name doesn't match the actual database column — check the relevant
Liquibase changelog against the entity class.

---

## 4. Quick reference

| Need | Where |
|---|---|
| View/query the database | https://console.neon.tech → `pos_system` project → SQL Editor |
| Reset DB password | Neon Console → `pos_system` → Connect → reset password |
| View backend logs | Render dashboard → `pos-system-backend` → Logs |
| Change env vars | Render dashboard → `pos-system-backend` → Environment |
| Trigger a manual redeploy | Render dashboard → `pos-system-backend` → Manual Deploy |
| Live API | https://pos-system-backend-gteh.onrender.com |
| Swagger UI | https://pos-system-backend-gteh.onrender.com/swagger-ui/index.html |
