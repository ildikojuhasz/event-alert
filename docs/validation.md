# Validation evidence

Record commands, outcomes, and notes per increment. Do not claim passes without evidence.

## Increment 0 — Project scaffold

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Unit / context test | `mvn verify` | Tests green | 1 test, 0 failures (2026-12-02) | Yes |
| Boot version | Startup log | `4.0.1` | `Spring Boot :: (v4.0.1)` | Yes |

## Increment 1 — Persistence

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | 16 tests, 0 failures (2026-12-02, pre–Inc-2 split) | Yes |
| Flyway on H2 | Logs | v1 without `flyway-database-h2` | Applied; H2 2.4.240 compatibility warning logged | Yes |
| Hibernate validate | Startup | No mismatch | Passes after migrate | Yes |
| Default profile startup | `DefaultProfileStartupIntegrationTest` | Context starts | Passed | Yes |
| Context restart + DB reopen | `ApplicationContextRestartPersistenceTest` | Event fields persisted | Passed; URL via CLI args; no `DB_CLOSE_DELAY` in test DB | Yes |
| Dedup constraint | Integration test | `DataIntegrityViolationException` | Passed | Yes |
| Alert delete + delivery | Integration test | `alert_id` + `alert_name` preserved | Passed; no alert FK | Yes |

**Local dev:** Cleared `./data/` before verify after V1 amendment (avoids Flyway checksum mismatch).

## Increment 2 — Security

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | 17 tests, 0 failures (2026-12-02) | Yes |
| Ingest auth | `SecurityIntegrationTest` | 401 without/invalid key | Passed | Yes |
| Operator auth | `SecurityIntegrationTest` | 401 without Basic on `/api/*`, `/admin` | Passed | Yes |
| Separation | Tests | Ingest key cannot access operator routes; Basic cannot ingest | Passed | Yes |
| Deny default | `GET /health` | 403 with valid operator | Passed | Yes |
| Blank credentials | Startup test | Application fails | `missingIngestApiKeyPreventsApplicationStartup` | Yes |