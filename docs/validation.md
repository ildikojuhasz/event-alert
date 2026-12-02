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

**Milestone (Inc 2 only, before ingest API staged):** `mvn verify` excluding `EventIngestIntegrationTest` — **39 tests, 0 failures** (2026-12-02).

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Credential binding | `AppSecurityPropertiesValidationTest` | Fail bind + Jakarta violations for blank `ingestApiKey`, `operatorUsername`, `operatorPassword` | Passed (8 cases) | Yes |
| Ingest auth | `SecurityIntegrationTest` | 401 without/invalid key; producer POST without CSRF | Passed | Yes |
| Operator auth | `SecurityIntegrationTest` | 401 invalid/missing Basic | Passed | Yes |
| Separation | Tests | Ingest key cannot access operator routes; Basic cannot ingest | Passed | Yes |
| Allowlist | Parameterized | Approved GET/POST/PUT/DELETE routes; nested paths denied | Passed | Yes |
| CSRF | `SecurityIntegrationTest` | Cookie + header flow via `GET /api/csrf`; 403 without/invalid token on `POST /api/alerts`; GET without CSRF OK | Passed (real cookie exchange, not mock CSRF post-processor only) | Yes |
| API key compare | Code review | `MessageDigest.isEqual` | Implemented | Yes |

**Full working tree (Inc 2 + Inc 3 unstaged):** `mvn verify` — **49 tests, 0 failures** (2026-12-02).

## Increment 3 — Event ingest (local; not committed)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Ingest matrix | `EventIngestIntegrationTest` | Types, validation, dedup, concurrent duplicate, auth | 10 tests, 0 failures | Yes |
| Unknown JSON | Test | 400 | Passed | Yes |
| Duplicate | Test | 409 `DUPLICATE_EVENT` | Passed | Yes |
| Concurrent | Test | One 201, one 409; single row | Passed (`RestClient`, random port) | Yes |