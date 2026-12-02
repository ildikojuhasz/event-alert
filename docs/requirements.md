# Requirements (approved product scope)

Product-level decisions are frozen unless explicitly reopened. See [decisions.md](decisions.md) for rationale and limitations.

## Core capabilities

- **Event ingest:** External producers submit contract-shaped events via REST (`X-API-Key`). Simulated upstream (Postman); no in-app detection or live feeds.
- **Alerts:** Global, single-tenant; REST CRUD (PUT full replace); typed per-event-type criteria; email and/or Slack destinations (Slack URL at application level).
- **Matching:** Type-specific optional criteria (news keywords, market symbol/threshold, earthquake magnitude); no global importance field.
- **Processing:** Async background processor; event states `PENDING` → `PROCESSING` → `COMPLETED` / `FAILED`; deliveries per alert × channel.
- **Notifications:** `REAL` or `SIMULATED` delivery mode (default simulated); no automatic retries or re-delivery.
- **Admin:** Read-only server-rendered UI; operator read APIs for tests.
- **Security:** Separate ingest key vs operator HTTP Basic; no auth bypass when credentials unset.

## Event types

`BREAKING_NEWS`, `MARKET_MOVEMENT`, `EARTHQUAKE`

## Submission artifacts

Meaningful Git commits, prompt history, validation evidence, Postman collection (built incrementally), working application.