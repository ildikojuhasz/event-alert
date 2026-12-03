# Event Alert MVP

Single-tenant service: external producers submit world events; global alerts match them; notifications go to **email** and/or **Slack**. Processing is asynchronous; delivery defaults to **SIMULATED** (no real network).

## Documentation

| Document | Purpose |
|----------|---------|
| [docs/requirements.md](docs/requirements.md) | Approved functional scope |
| [docs/decisions.md](docs/decisions.md) | Engineering decisions (incl. D1–D68) |
| [docs/traceability.md](docs/traceability.md) | Requirements → implementation → evidence |
| [docs/validation.md](docs/validation.md) | Per-increment validation evidence |
| [docs/execution-plan.md](docs/execution-plan.md) | Stack, architecture, increments |
| [docs/process/prompt-log.md](docs/process/prompt-log.md) | Chronological navigation index for AI-assisted work (not a full transcript) |
| [docs/ai-history/cursor_project_analysis_and_planning.md](docs/ai-history/cursor_project_analysis_and_planning.md) | Cursor planning, analysis, and implementation dialogue export (**included in submission**) |

**AI interaction records:** The repository includes the Cursor export above. An independent **ChatGPT** review conversation is **not** stored as a file here; it is provided at submission time via a **shared conversation link in the submission email** (the URL is intentionally omitted from the repo). Additional IDE/agent material may exist outside the export; the docs do **not** claim a complete archive of every interaction.

Postman: [docs/postman/event-alert-ingest.postman_collection.json](docs/postman/event-alert-ingest.postman_collection.json)

## Prerequisites

- Java 21
- Maven 3.6.3+

## Build and test

```bash
mvn verify
```

## Configuration

Spring Boot does **not** load a project-root `.env` file automatically (no dotenv unless you add one). Use [.env.example](.env.example) as a reference and set environment variables in your shell or IDE.

### Windows PowerShell (SIMULATED — no SMTP/Slack)

```powershell
$env:INGEST_API_KEY = "your-ingest-key"
$env:OPERATOR_USERNAME = "operator"
$env:OPERATOR_PASSWORD = "change-me"
$env:DELIVERY_MODE = "SIMULATED"
mvn spring-boot:run
```

### REAL delivery (optional)

Also set when `DELIVERY_MODE=REAL`:

- `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`
- `SMTP_AUTH`, `SMTP_STARTTLS` (defaults `true` in `application.yml`)
- `MAIL_FROM` (single sender address)
- `SLACK_WEBHOOK_URL` (HTTPS; supported Slack webhook hosts only)

REAL mode validates configuration per channel at delivery time; missing config yields **FAILED** deliveries, not silent fallback to SIMULATED.

Never commit real credentials or a populated `.env` file.

## Run

```bash
mvn spring-boot:run
```

Default HTTP port: **8080** (`SERVER_PORT`). File-backed H2 data: `./data/` (gitignored).

**Flyway:** Applied migrations must remain **immutable** in any environment where you need to keep data. Never edit migration files that have already run on a database you intend to preserve. Add a new `V{n}__*.sql` migration for schema changes instead. Disabling Flyway checksum validation is not acceptable for this project.

For **disposable local development only**, if you intentionally accept **total loss** of data under `./data/`, you may delete that directory (or use a fresh database URL) so Flyway can apply migrations from scratch — for example after amending a migration during active development before first submission. This is not a general production or persistence recovery strategy. Historical validation notes record intentional `./data/` resets during development (see [validation.md](docs/validation.md)).

## Authentication

| Role | Scope | Mechanism |
|------|--------|-----------|
| **Producer** | `POST /api/events` only | Header `X-API-Key` (`INGEST_API_KEY`) — no CSRF |
| **Operator** | Alerts, read APIs, admin, CSRF | HTTP Basic (`OPERATOR_USERNAME` / `OPERATOR_PASSWORD`) |

### Operator CSRF (mutating REST)

1. `GET /api/csrf` with Basic auth.
2. Use JSON field `token` and cookie `XSRF-TOKEN` (HttpOnly).
3. On `POST` / `PUT` / `DELETE` operator routes: Basic auth + `X-XSRF-TOKEN` header + `XSRF-TOKEN` cookie.

### Operator read (no CSRF)

- `GET /api/alerts`, `GET /api/alerts/{id}`, `GET /api/events`, `GET /api/deliveries`
- Browser: `GET /admin` (Thymeleaf, read-only)

### Alert CRUD (operator Basic + CSRF on writes)

| Method | Path | Auth | CSRF |
|--------|------|------|------|
| `POST` | `/api/alerts` | Basic | Required |
| `GET` | `/api/alerts` | Basic | No |
| `GET` | `/api/alerts/{id}` | Basic | No |
| `PUT` | `/api/alerts/{id}` | Basic | Required |
| `DELETE` | `/api/alerts/{id}` | Basic | Required |

`GET /api/csrf` (Basic) materializes the CSRF token for mutating calls.

Read APIs return **full lists** (no pagination or filtering). Refresh the admin page manually to see new processing results.

## Postman

1. Import [docs/postman/event-alert-ingest.postman_collection.json](docs/postman/event-alert-ingest.postman_collection.json).
2. Set collection variables: `baseUrl`, `INGEST_API_KEY`, `OPERATOR_USERNAME`, `OPERATOR_PASSWORD` (empty placeholders in the file).
3. Run folders individually or use **Collection Runner**.

**Read workflow (SIMULATED):**

- Application must use `DELIVERY_MODE=SIMULATED`.
- Run via **Collection Runner** (not single Send for the poll step).
- Set request **delay** ~**500 ms**; poll limit **30** (see folder description).
- Validates two-channel alert, COMPLETED event, SIMULATED deliveries, alert delete with historical deliveries retained.

## Event ingest (all types)

**Required on every event:** `source`, `externalId`, `eventType`, `occurredAt`, `title`  
**Optional (all types):** `summary`  
Unknown JSON properties are rejected.

**Type-specific fields (must not be sent for incompatible types):**

| `eventType` | Additional fields |
|-------------|-------------------|
| `BREAKING_NEWS` | — |
| `MARKET_MOVEMENT` | `symbol`, `changePercent` |
| `EARTHQUAKE` | `magnitude` |

`changePercent` is the **signed** percentage change relative to the **previous trading session’s official closing price** (documented product interpretation; no alternate basis field).

## Alert criteria and matching

Matching is **per alert**, at processing time. There is no global importance score.

| `eventType` | Alert criteria fields | Matching rule |
|-------------|----------------------|---------------|
| `BREAKING_NEWS` | Optional `keywords` | If keywords omitted, null, or empty → matches **any** `BREAKING_NEWS` event. Otherwise **case-insensitive substring** match; **OR** across keywords; searched in **title and summary** (`Locale.ROOT`). |
| `MARKET_MOVEMENT` | Optional `criteriaSymbol`, optional `minAbsChangePercent` | If both set → **AND**: normalized **exact** symbol match (ingest `symbol` uppercased) **and** `abs(changePercent) >= minAbsChangePercent` (**inclusive**). Either field omitted → that limb is unrestricted. |
| `EARTHQUAKE` | Optional `minMagnitude` | If set → event `magnitude >= minMagnitude` (**inclusive**). Omitted → any magnitude for that type. |

Alert must enable at least one channel: `emailTo` and/or `slackEnabled`.

## Processing and delivery statuses

**Event (`processing_status`):** `PENDING` → `PROCESSING` → `COMPLETED` or `FAILED`

**`COMPLETED`:** All planned deliveries for the event have reached a **terminal** delivery status and outcomes are **persisted** (`SENT`, `FAILED`, or `SIMULATED`). Individual deliveries may have **failed**. Events with **no matching alerts** also become `COMPLETED` after planning (no delivery rows).

**Delivery (`status`):** `PENDING` → terminal:

| Status | Meaning |
|--------|---------|
| **SIMULATED** | Processing finished without contacting an external provider (default app mode). |
| **SENT** | External transport **accepted** the request (e.g. SMTP handoff or Slack HTTP 2xx). **Does not guarantee** the recipient received or read the message. |
| **FAILED** | Delivery attempt failed (configuration, transport, or controlled adapter error). |

Background scheduler claims `PENDING` events (configurable interval). Interrupted `PROCESSING` events are **not** auto-reset on restart.

## Persistence

- H2 file database under `./data/`
- Flyway `V1` schema + `V2` captured email recipient on deliveries
- Alert hard-delete; delivery rows keep historical `alert_id` and `alert_name`
- Email recipient captured at planning time and not updated when the alert changes later

## Known limitations (MVP)

- Simulated acquisition via ingest API / Postman, not live feeds.
- Single tenant; **trusted operators** — not hardened for unrestricted public internet deployment.
- One app-level Slack webhook; one app instance and poller.
- No notification retries, manual replay APIs, or exactly-once delivery guarantee.
- No recovery of stuck `PROCESSING` or re-run of historical `PENDING` deliveries.
- If a provider accepts a message but outcome **persistence fails**, delivery state may be **uncertain** (no compensating transaction).
- **External REAL SMTP and Slack** have automated tests only; **not verified** against authorized providers.
- Admin UI is not an atomic cross-section of the database.

**HTTPS** is required in non-local deployments to protect **HTTP Basic** credentials, **ingest API keys**, and **CSRF cookies** in transit.