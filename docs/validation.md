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

**Stub isolation fix (79bbfd6 + follow-up):** production JAR contains no test operator stubs (`src/test/java` only).

## Increment 3 — Event ingest

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **66 tests, 0 failures** (2026-12-02) | Yes |
| Ingest matrix | `EventIngestIntegrationTest`, `EventIngestValidationIntegrationTest` | Types, strict JSON, dedup, concurrent duplicate, auth | Passed | Yes |
| Duplicate detection unit | `EventIngestServiceDuplicateDetectionTest` | Targeted constraint only | Passed | Yes |
| Postman | Newman / manual | Collection with test scripts | Newman not run in CI; collection under `docs/postman/` with prerequest IDs | Documented |

## Increment 4 — Alert REST

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **91 tests, 0 failures** (2026-12-02) | Yes |
| CRUD + validation | `AlertIntegrationTest`, `AlertValidationIntegrationTest` | D16–D22 corrections, CSRF HttpOnly, matrix coverage | Passed | Yes |
| Security regression | `SecurityIntegrationTest` | HttpOnly `XSRF-TOKEN`; producer/operator separation | Passed | Yes |
| Postman | Newman / manual | Ingest + alert workflow in `docs/postman/` | **Not executed** (Newman unavailable in agent environment) | Documented |
| HTTP smoke | Manual PowerShell against running app | Ingest + CSRF + alert CRUD | Ingest **200**; CSRF cookie **HttpOnly**; alert POST **401** (session did not retain CSRF cookie + Basic in one `Invoke-RestMethod` flow — coverage via integration tests) | Partial |
| Review corrections | Code review D16–D25 | Approved fixes only | Implemented; post-commit fix for D18 DB microsecond alignment | Yes |