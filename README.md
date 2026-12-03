# Event Alert MVP

Single-tenant service: ingest world events, match global alerts, deliver email and Slack notifications.

## Documentation

| Document | Purpose |
|----------|---------|
| [docs/requirements.md](docs/requirements.md) | Approved functional scope (summary) |
| [docs/decisions.md](docs/decisions.md) | Engineering decisions and limitations |
| [docs/validation.md](docs/validation.md) | Validation evidence per increment |
| [docs/execution-plan.md](docs/execution-plan.md) | Stack, architecture, increments, time budget |
| [docs/process/prompt-log.md](docs/process/prompt-log.md) | AI prompt history (submission artifact) |

## Prerequisites

- Java 21
- Maven 3.6.3+

## Configuration

Spring Boot does **not** load a project-root `.env` file automatically. Use [.env.example](.env.example) as a reference and set environment variables in your shell or IDE before `mvn spring-boot:run`.

**Windows PowerShell (current session):**

```powershell
$env:INGEST_API_KEY = "your-ingest-key"
$env:OPERATOR_USERNAME = "operator"
$env:OPERATOR_PASSWORD = "change-me"
$env:DELIVERY_MODE = "SIMULATED"
# Optional REAL mode: SMTP_HOST, SMTP_PORT, SMTP_USERNAME, SMTP_PASSWORD, SMTP_AUTH, SMTP_STARTTLS, MAIL_FROM, SLACK_WEBHOOK_URL (see .env.example).
mvn spring-boot:run
```

Do not commit secrets or real `.env` files.

### Operator CSRF (Postman / REST clients)

Operator mutating calls use **HTTP Basic** plus **cookie CSRF** (stateless auth; CSRF is not skipped).

1. `GET /api/csrf` with operator Basic auth.
2. Read JSON `token` and store the `XSRF-TOKEN` cookie from the response (the cookie is **HttpOnly**; use the JSON `token` for the header).
3. On `POST` / `PUT` / `DELETE` to operator routes, send:
   - `Authorization: Basic …`
   - Cookie `XSRF-TOKEN=<value from step 2>`
   - Header `X-XSRF-TOKEN: <token from step 2>`

Producer ingest (`POST /api/events`) uses only `X-API-Key` — no CSRF.

Operator read-only: `GET /api/events`, `GET /api/deliveries`, and browser `GET /admin` (HTTP Basic, no CSRF on GET). These endpoints return full lists (no pagination). The admin page is for small datasets; refresh manually to see new processing results.

Postman **Read workflow (SIMULATED)** must run in **Collection Runner** with **DELIVERY_MODE=SIMULATED** (request delay ~500 ms; poll limit 30). See collection description.

Use HTTPS in non-local environments so CSRF cookies are not sent over cleartext.

## Build and test

```bash
mvn verify
```

## Run

```bash
mvn spring-boot:run
```

Set all `app.security` and delivery variables (see `.env.example`) before running. Spring Boot does not load `.env` automatically.

**Flyway:** If you previously started the app against an older `V1__initial_schema.sql`, delete the local `./data/` directory so Flyway can apply the current migration (do not disable checksum validation).

Local delivery mode defaults to `SIMULATED` via `application.yml`.