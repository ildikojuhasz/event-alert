# Requirements traceability (MVP submission)

Maps approved product requirements to implementation and evidence. Does not expand scope beyond [requirements.md](requirements.md) and [decisions.md](decisions.md).

## Legend

| Tag | Meaning |
|-----|---------|
| **Verified** | Automated `mvn verify` and/or documented manual acceptance |
| **Simulated** | End-to-end behavior verified in `SIMULATED` delivery mode |
| **Unverified ext.** | Implemented with automated adapter tests; not tested against authorized external SMTP/Slack |

## Traceability matrix

| Requirement / interpretation | Ambiguity / resolution | Implementation | Evidence | Status |
|------------------------------|------------------------|----------------|----------|--------|
| Ingest world events via REST | No live feeds; Postman as producer | `POST /api/events`, `X-API-Key`, strict JSON, dedup | `EventIngestIntegrationTest`, Postman ingest folder, manual acceptance | **Verified** |
| Dedup by source + external ID | 409 vs 201 on duplicate | DB unique index, `DUPLICATE_EVENT` | Ingest + Postman duplicate workflow | **Verified** |
| Three event types with typed fields | Keyword vs symbol/magnitude rules | Parser + JPA columns | `EventIngestValidationIntegrationTest` | **Verified** |
| Global alerts, single tenant | No per-user ownership | `alerts` table, operator CRUD | `AlertIntegrationTest` | **Verified** |
| Alert matching (optional criteria) | No global importance score | `AlertMatcher`, type-specific rules | `AlertMatcherTest`, processor integration | **Verified** |
| Async processing | Ingest returns before notify | Scheduler + orchestrator | `EventProcessingIntegrationTest`, manual read workflow | **Verified** |
| Delivery per alert × channel | Historical identity on alert delete | `delivery_records`, captured `email_recipient` | Persistence + admin tests | **Verified** |
| EMAIL + SLACK notifications | One Slack webhook in config | Channels + dispatcher, REAL/SIMULATED | Unit + integration tests | **Simulated** (default); REAL adapters **Unverified ext.** |
| Flexible notification channels (future) | Not a plugin framework | `NotificationChannel` interface; `EmailNotificationChannel`, `SlackNotificationChannel`; `NotificationDispatcher` registration map; `DeliveryChannel` enum | `NotificationDispatcherTest`, channel adapter tests | **Designed for extension:** new channel needs implementation, config guard rules, likely enum/API/admin/DB updates — not dynamic plugins |
| Operator vs producer security | Separate chains, CSRF on writes | `SecurityConfig`, filters | `SecurityIntegrationTest`, `OperatorRealHttpSecurityIntegrationTest` | **Verified** |
| Read-only admin + read APIs | No pagination/filter | Thymeleaf `/admin`, `GET /api/events`, `/api/deliveries` | `AdminReadIntegrationTest`, manual admin + Postman | **Verified** |
| SIMULATED default startup | No SMTP/Slack required | `app.delivery.mode` default | `DefaultProfileStartupIntegrationTest`, disposable DB startup (Inc 9) | **Verified** |

## Intentional limitations (deferred / out of scope)

- Live external event feeds, normalizers, or admin-side event injection.
- Per-operator accounts, JWT, or public multi-tenant deployment hardening.
- Notification retries, manual replay, or recovery of stuck `PROCESSING` events.
- Exactly-once delivery; provider `SENT` ≠ guaranteed recipient receipt.
- Paginated/filtered read APIs; atomic admin dashboard snapshot.
- Swagger/OpenAPI UI, message brokers, horizontal scaling.

## Review corrections

Review corrections **D1–D77** are summarized in [decisions.md](decisions.md) and evidenced per increment in [validation.md](validation.md). Detailed review prompts and approvals are in the Cursor export and IDE transcripts — not itemized per `D{n}` in validation.md.

## Evidence sources

| Source | Role |
|--------|------|
| `mvn verify` | Primary automated regression (see validation.md per increment) |
| Postman `docs/postman/event-alert-ingest.postman_collection.json` | Manual functional workflows (operator-imported; variables configured in UI) |
| Manual acceptance (2026-12-03) | Increment 8 sign-off — recorded in validation.md; not re-run by Cursor in Inc 9 |
| Cursor interaction export | [ai-history/cursor_project_analysis_and_planning.md](ai-history/cursor_project_analysis_and_planning.md) — **included** in submission (refreshed 2026-12-03 export); planning through implementation increments. Completeness of all IDE/agent sessions **not verified** beyond this file. |
| Prompt log | [process/prompt-log.md](process/prompt-log.md) — concise chronology; navigation only |
| Independent ChatGPT review | **Not** a repo file — shared conversation link supplied in **submission email** (URL not stored in repo); content/access **not verified** from repository artifacts |