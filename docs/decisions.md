# Engineering decisions log

Entries: **Decision** | **Alternatives** | **Rationale** | **Limitations** | **Revisit if**

## Stack (Increment 0)

| Item | Decision |
|------|----------|
| Runtime | Java 21 |
| Framework | Spring Boot **4.0.1** (GA, Maven Central) |
| Build | Maven |
| Persistence | JPA + file-backed H2 + Flyway (schema from Increment 1) |
| UI | Thymeleaf admin (later increment) |
| HTTP | `spring-boot-starter-webmvc` (Boot 4 modular starter) |
| Tests | JUnit 5, Boot test starters, Awaitility (async tests later) |

**Alternatives rejected:** Boot 3.x (superseded by approval), PostgreSQL for MVP (deferred), JSON alert criteria blob (typed fields required).

## Product (summary — see requirements.md)

| Area | Decision |
|------|----------|
| Event source | Postman + ingest API; no mock feed / admin inject |
| Importance | Subscriber-relative via alert criteria only |
| Dedup | `(source, externalId)` unique; HTTP 409 `DUPLICATE_EVENT` |
| Processing | Async poller; **no** startup reset of `PROCESSING` |
| Completion | Event `COMPLETED` only after all delivery attempts recorded |
| Alert delete | Hard delete; preserve delivery history with historical alert id/name |
| Users | No accounts; operator-trusted email validation |

## Increment 0 — scaffold

| Item | Decision |
|------|----------|
| Flyway | On classpath; **disabled** until Increment 1 (`spring.flyway.enabled: false`) |
| JPA tests | In-memory H2, `create-drop`, profile `test` |
| Delivery mode default | `SIMULATED` via `app.delivery.mode` |
| Secrets | Env-backed placeholders in `application.yml`; see [../.env.example](../.env.example) |
| Flyway H2 module | **Verified:** `spring-boot-starter-flyway` alone migrates H2 2.4; warning about H2 version newer than Flyway’s tested version is acceptable for MVP |
| SMTP / mail defaults | **Increment 7:** validate REAL-mode SMTP; finite network timeouts; do not mask missing REAL config with implicit localhost defaults |
| `.env` | Not auto-loaded by Spring Boot; operators set env vars explicitly (see README) |
| Awaitility version | Managed by Spring Boot BOM; no explicit version in `pom.xml` |

## Increment 1 — persistence schema

| Item | Decision |
|------|----------|
| Event entity name | `EventRecord` (maps to `events` table; avoids collision with Java `Event`) |
| Alert keywords | `@ElementCollection` + `alert_keywords` (`keyword_order`, `keyword`) |
| Typed criteria columns | `criteria_symbol`, `min_abs_change_percent`, `min_magnitude` on `alerts` |
| Dedup | `UNIQUE (source, external_id)` on `events` |
| Delivery history | Immutable `alert_id` (UUID) + `alert_name` on `delivery_records`; **no FK** to `alerts` (hard delete alerts) |
| Indexes | `events.processing_status`, `delivery_records.event_id` only |
| Repositories | JPA built-in methods only (YAGNI); no pending-event query until Increment 6 |
| Local Flyway checksum | If `./data/` was migrated before V1 edits: delete `./data/` and re-run; do **not** disable checksum validation |

**Alternatives rejected:** soft delete, alert restoration, delivery→alert JPA association.

### Deferred (do not pre-implement)

| Increment | Consideration |
|-----------|----------------|
| 3–4 | REST request length validation aligned with DB column limits |
| 3 | Map DB unique violations to HTTP 409 under concurrent ingest (existence check insufficient) |
| 4 | Full PUT clears obsolete type-specific criteria |
| 4 | Keyword-only updates maintain `alerts.updated_at` correctly |
| 4–6 | Load lazy keyword collections inside transactions |
| 6 | Bounded query for next `PENDING` event (not load-all) |

## Increment 2 — security

| Item | Decision |
|------|----------|
| Producer | `X-API-Key` header; valid only for `POST /api/events` |
| Operator | HTTP Basic; `/api/**` (except ingest path semantics) and `/admin/**` |
| Credentials | `@NotBlank` on `app.security.*`; context fails if blank |
| Default policy | `denyAll()` for unlisted routes |
| CSRF | Ignored for `/api/**` (Basic/API clients); admin is GET-only until Increment 8; document re-evaluation for mutating admin forms |
| Sessions | `STATELESS` |
| Operator password | BCrypt-hashed in-memory user (env provides plaintext) |