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
| Flyway H2 module | Use `spring-boot-starter-flyway` only unless Flyway fails on H2 at runtime (verify per Flyway docs before adding `flyway-database-h2`) |
| SMTP / mail defaults | **Increment 7:** validate REAL-mode SMTP; finite network timeouts; do not mask missing REAL config with implicit localhost defaults |
| `.env` | Not auto-loaded by Spring Boot; operators set env vars explicitly (see README) |
| Awaitility version | Managed by Spring Boot BOM; no explicit version in `pom.xml` |