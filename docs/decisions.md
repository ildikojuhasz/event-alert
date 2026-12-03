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
| Repositories | JPA built-in methods only (YAGNI) through Increment 5 |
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
| Filter chains | **Two** `@Order`ed `SecurityFilterChain` beans: (1) `POST /api/events` only — API key, `INGEST`, CSRF off, no HTTP Basic; (2) all other requests — HTTP Basic, cookie CSRF, method-specific allowlist, `denyAll()` default |
| Producer | `X-API-Key` header; constant-time compare via `MessageDigest.isEqual` (UTF-8 bytes); principal `ingest-producer` (no secrets in principal/logs) |
| Operator | HTTP Basic; authorities `OPERATOR` on allowlisted methods/paths only |
| Credentials | `@NotBlank` on `app.security.*`; binding fails on missing/blank/whitespace (`ApplicationContextRunner` + Jakarta Validation tests) |
| CSRF | `CookieCsrfTokenRepository` (`httpOnly=false`, path `/`) on operator chain; `GET /api/csrf` (operator) materializes token + `XSRF-TOKEN` cookie; state-changing operator requests require `X-XSRF-TOKEN` header + cookie; safe GETs without submitted CSRF |
| HTTPS | Cookie CSRF assumes HTTPS in non-local deployment (`Secure` flag behavior per Spring Security defaults + reverse proxy) |
| Postman (operator writes) | `GET /api/csrf` with Basic auth → copy `token` and `Set-Cookie: XSRF-TOKEN` → send both on `POST`/`PUT`/`DELETE` to operator APIs |
| Sessions | `STATELESS` |
| Operator password | BCrypt in-memory user (plaintext from env) |
| Rejected | JWT, refresh tokens, DB users, CSRF disabled for Postman convenience, single combined filter chain |

**Operator read routes (Inc 8+):** `GET /api/events`, `GET /api/deliveries`, and `GET /admin` are implemented in production; no test stub controllers.

## Increment 3 — event ingest

| Item | Decision |
|------|----------|
| Endpoint | `POST /api/events` (producer chain) |
| Response | `201` + `{ "id": "<uuid>" }` only after persist; `PENDING` status |
| Dedup | DB `UNIQUE (source, external_id)` → `409` `DUPLICATE_EVENT` (incl. concurrent); no overwrite |
| Validation | Unknown JSON rejected (`fail-on-unknown-properties`); ISO-8601 `occurredAt` with `Z` or offset; type-specific fields; lengths vs DB; `symbol` normalized `Locale.ROOT` uppercase |
| `changePercent` | Signed % vs previous session official close (documented; no `changePercentBasis`) |
| JSON | Spring Boot 4 uses **Jackson 3** (`tools.jackson`); ingest parses `JsonNode` via `EventIngestRequestParser` (strict types + explicit-null tracking). Global `fail-on-unknown-properties` remains for future DTOs. |
| Normalization | `source` and `externalId` trimmed before deduplication/persistence; optional blank `summary` omitted |
| Dedup mapping | `ConstraintViolationException.getConstraintName()` when present; H2 message fallback only for `UK_EVENTS_SOURCE_EXTERNAL_ID` (see `EventIngestService`) |

## Increment 4 — alert management REST

| Item | Decision |
|------|----------|
| Transport | `JsonNode` + `AlertRequestParser` (Jackson 3 / strict types, incompatible explicit nulls) |
| IDs | `AlertIdParser` — canonical UUID string only (`400`); `404` when absent |
| PUT | Full replace via `applyConfiguration()`; `markUpdated()` before save (no `@PreUpdate` on `updatedAt`); timestamps truncated to **microseconds** to match H2 JDBC / JSON |
| Response | `AlertResponse.from()` omits incompatible criteria fields; `@JsonInclude(NON_NULL)` |
| DELETE | Hard delete; delivery history keeps `alert_id` + `alert_name` |
| Channels | At least one of configured `emailTo` or `slackEnabled=true` |
| Keywords | Max 255 chars after trim; optional on `BREAKING_NEWS` |
| Market symbol | Empty/whitespace `criteriaSymbol` → `400`; omit/null → unrestricted |
| Email | Jakarta Mail `InternetAddress` syntactic validation only (single address; no deliverability check) |
| CSRF cookie | Default `CookieCsrfTokenRepository` (**HttpOnly**); token via `GET /api/csrf` body |
| CSRF vs Tomcat ERROR dispatch | `dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()` on operator chain so a failed CSRF check returns **403** instead of **401** after internal `/error` dispatch |
| Postman CSRF sync | Collection-level test script mirrors `XSRF-TOKEN` cookie into `csrfToken` after each response |

## Increment 5 — alert matching

| Item | Decision |
|------|----------|
| Components | `AlertMatcher` (pure rules) + `AlertMatchingService` (`findByEnabledTrueAndEventType`, lazy keyword init) |
| Scope | No HTTP, poller, delivery, or notification side effects |
| News | Empty/null keywords ⇒ match all; else case-insensitive substring OR across title+summary (`Locale.ROOT`) |
| Market | Optional exact symbol + optional `abs(changePercent) >= minAbsChangePercent` (AND when both set) |
| Earthquake | Optional inclusive `magnitude >= minMagnitude` |
| Limitations | Substring keywords only; no semantic matching; missing numeric event fields fail threshold criteria |

## Increment 6 — asynchronous event processing

| Item | Decision |
|------|----------|
| Ingest | Unchanged: **201** + `PENDING` only; matching not synchronous |
| Worker | Single instance; `EventProcessorScheduler` + `fixedDelay` poll; `max-events-per-poll` bound |
| Scheduler tests | Disabled in `test` profile; per-test enable for Awaitility |
| Claim | `EventClaimService` `@Transactional`: oldest `PENDING` → `PROCESSING`, commit |
| Planning | `EventDeliveryPlanningService` `@Transactional`: match at processing time; create `PENDING` deliveries; **COMPLETED** only when zero matches |
| Pending deliveries | Events with planned deliveries stay **`PROCESSING`** until Increment 7 executes notifications |
| Orchestration | `EventProcessingOrchestrator` non-transactional; calls separate transactional services (no self-invocation) |
| Failure | `EventProcessingFailureService` marks `FAILED` in a fresh transaction after planning errors |
| Restart | No reset of stuck `PROCESSING`; `PENDING` reclaimed after restart |
| Query | `findFirstByProcessingStatusOrderByCreatedAtAsc(PENDING)` |
| Email recipient | Flyway V2 `delivery_records.email_recipient` captured at planning; immutable |
| Failure logging | Orchestrator logs processing errors; `markFailed` silent; FAILED persistence not guaranteed if DB unavailable |
| Config validation | `@Positive` on `pollIntervalMs` and `maxEventsPerPoll` |

## Increment 7 — notification delivery

| Item | Decision |
|------|----------|
| Channels | `NotificationChannel` (EMAIL, SLACK); `NotificationDispatcher` rejects duplicate registrations and missing implementations |
| Modes | `SIMULATED` default (`@NotNull` on `app.delivery.mode`); missing/invalid mode never implies `REAL` |
| REAL config | Channel-specific validation at delivery time via `RealModeDeliveryGuard`; `SIMULATED` needs no provider config |
| SMTP | Env-driven auth/STARTTLS (`SMTP_AUTH`, `SMTP_STARTTLS`, default `true`); finite timeouts; no hardcoded credentials |
| Slack | HTTPS webhook host allowlist; JSON payload with `mrkdwn: false`, `link_names: false`, escaped text |
| Errors | Controlled `NotificationFailureDescriptions` only; no raw provider bodies, URLs, or exception text in persistence/logs |
| Outcomes | `PENDING` → `SENT` \| `FAILED` \| `SIMULATED` only; terminal rows not overwritten; `attemptedAt` before dispatch |
| Failures | Expected transport/config → per-delivery `FAILED`; unexpected execution/persistence → event `FAILED` via existing path |
| Recipient | Immutable `delivery_records.email_recipient` for EMAIL |
| Lifecycle | Plan (TX) → execute transports (no TX) → record outcome per delivery (TX) → `COMPLETED` when no `PENDING` deliveries |
| Limitations | No retries; `SENT` = transport acceptance only; external SMTP/Slack acceptance unverified without authorized provider tests |
| Verification | Engineering validation recorded **2026-12-03** (assignment date); environment clock may differ |

## Increment 8 — read APIs and admin

| Item | Decision |
|------|----------|
| REST | `GET /api/events`, `GET /api/deliveries` — operator Basic; response DTOs only |
| Admin | `GET /admin` Thymeleaf; `ApplicationReadService`; text escaping; no writes |
| Event DTO | Common `summary` for all types; omit incompatible type-specific fields (D58) |
| Sort | Events/deliveries: `createdAt` desc then `id` desc; alerts: `name` asc then `id` asc (D59) |
| Admin UX | “Any event of this type” when no criteria; wrapping cells (D60) |
| Limits | No pagination/filter/search; non-atomic admin snapshot; manual refresh (D67) |
| Postman | Collection v2.1 JSON; D68 removed invalid trailing comma in collection prerequest `exec` (found on manual import) |