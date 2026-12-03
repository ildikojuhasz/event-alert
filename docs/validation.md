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
| Postman | Newman / manual | Ingest + alert workflow in `docs/postman/` | **Manual Alert Workflow all steps passed** (2026-12-03); Newman not run | Yes (manual) |
| HTTP smoke | Manual PowerShell against running app | Ingest + CSRF + alert CRUD | Ingest **200**; CSRF cookie **HttpOnly**; alert POST **401** (session did not retain CSRF cookie + Basic in one `Invoke-RestMethod` flow — coverage via integration tests) | Partial |
| Review corrections | Code review D16–D25 | Approved fixes only | Implemented; post-commit fix for D18 DB microsecond alignment | Yes |

### Increment 4 corrective — CSRF status + Postman sync (2026-12-03)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Root cause | Postman + TRACE | CSRF failure returned **401** via secondary `/error` dispatch + `BasicAuthenticationEntryPoint` | Confirmed; operator chain lacked `DispatcherType.ERROR` permit | Documented |
| Fix | `SecurityConfig` | Preserve **403** for missing/invalid CSRF | `dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()` | Yes |
| Postman | Collection test script | Keep `csrfToken` in sync with `XSRF-TOKEN` cookie after rotated `Set-Cookie` | Collection-level sync script added | Yes |
| Real HTTP tests | `OperatorRealHttpSecurityIntegrationTest` | Tomcat + cookie jar: 201/403/401 matrix | **7 tests**, 0 failures | Yes |
| MockMvc regression | `SecurityIntegrationTest` | Unchanged CSRF expectations | Passed in full verify | Yes |
| Full verify | `mvn verify` | All tests green | **121 tests**, 0 failures (2026-12-03) | Yes |
| Postman execution | Newman / manual | Updated collection | **Manual Alert Workflow passed** (2026-12-03, running app); Newman **not** run | Yes (manual) |

## Increment 5 — Alert matching (review; uncommitted)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Unit matrix | `AlertMatcherTest` | M2–M4 rules, 0/1/N matches | Passed | Yes |
| Repository + lazy keywords | `AlertMatchingIntegrationTest` | Keywords loaded inside `@Transactional` read | Passed | Yes |
| Full verify | `mvn verify` | All tests green | **121 tests**, 0 failures (2026-12-03) | Yes |
| Wiring to ingest/processor | Code review | Matcher only; no async notify | Not wired at Inc 5 | Yes |
| Postman (manual) | Alert Workflow | Full pass after CSRF sync | **All steps passed** (2026-12-03) | Yes |

## Increment 6 — Async processor

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **143 tests**, 0 failures (2026-12-03) | Yes |
| Corrections D31–D38 | Review items | Validation, rollback, recipient, scheduler isolation | Implemented | Yes |
| Notifications | Code review | Planning only (pre–Inc 7) | Superseded by Inc 7 | Yes |

## Increment 7 — Notification delivery (D39–D57)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **166 tests**, 0 failures (2026-12-03) | Yes |
| Corrections D39–D57 | Review matrix | Dispatcher, guards, lifecycle, tests, docs | Implemented | Yes |
| Modes | `NotificationDispatcherTest`, `RealModeDeliveryGuardTest` | SIMULATED default; duplicate/missing channel; per-field REAL gates | Passed | Yes |
| Slack transport | `SlackNotificationChannelTest` (MockWebServer) | JSON payload, HTTP matrix, timeout, no secret leakage | Passed | Yes |
| Email transport | `EmailNotificationChannelTest` | Mime capture, header safety, controlled SMTP failures | Passed | Yes |
| Concurrency | `NotificationDeliveryIntegrationTest` | Latch-based ingest independence | Passed | Yes |
| REAL mixed | `RealModeMixedDeliveryIntegrationTest` | SENT + FAILED, timestamps, no repeat | Passed | Yes |
| Tx boundary | `NotificationTransactionBoundaryIntegrationTest` | No active TX during channel call; PENDING visible | Passed | Yes |
| Lifecycle | `DeliveryOutcomeServiceTest` | Terminal transitions; reject overwrite | Passed | Yes |
| External REAL smoke | Manual SMTP/Slack | Provider acceptance | **Not run** | Documented |
| SIMULATED startup | `DefaultProfileStartupIntegrationTest` | No SMTP/Slack required | Passed in full verify | Yes |

## Increment 7 — commit note

Increment 7 commit `19dd642` (`feat: notification delivery with simulated and real channels`) was created **manually** after an automated `git commit` in the agent environment failed with `error: unknown option 'trailer'` (root cause not verified here).

## Increment 8 — Admin view and read APIs (D58–D68)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **191 tests**, 0 failures (2026-12-03) | Yes |
| D58–D67 | Review corrections | Summary preservation, sort, admin UX, tests, security, Postman | Implemented | Yes |
| DTO / mapping | `EventReadResponseTest`, `AdminReadIntegrationTest` | All event types; earthquake summary | Passed | Yes |
| Security | `SecurityIntegrationTest` | 400 `VALIDATION_ERROR`; unsupported methods on read routes | Passed | Yes |
| D68 Postman JSON | `node -e "JSON.parse(...)"` | Valid collection v2.1 | Trailing comma removed from collection prerequest `exec`; prior agent check was insufficient; defect found on **manual Postman import** | Yes |
| Postman (Cursor) | Newman | Automated run | **Not executed** in agent environment | N/A |
| Postman (manual) | Collection Runner + browser | User acceptance (2026-12-03) | **Passed**: import, ingest, duplicate, alert CRUD, SIMULATED read workflow (repeatable), admin UI | Yes (manual) |
| HTTP smoke (Cursor) | Isolated port / in-memory H2 | Partial automated smoke | Passed on **18089** when default `./data` locked | Partial (agent only) |
| Credentials in diff | Review | No secrets / no `./data/` files staged | None found | Yes |

### Read-side MVP limitations (D67)

- `GET /api/events` and `GET /api/deliveries` return full datasets (no pagination or filtering).
- Admin page targets small datasets and trusted operators; manual refresh required.
- Admin sections load in separate read-only transactions (not one atomic snapshot).

### Manual acceptance (operator; not executed by Cursor)

Verified against running app with file-backed H2, corrected Postman collection (variables set after import), and browser admin:

- Normal startup; all ingest and workflow folders; repeated read workflow without DB cleanup.
- Admin: all event types, criteria, destinations, COMPLETED processing, one-to-many matching, EMAIL+SLACK SIMULATED deliveries, captured recipients, attempt timestamps, deliveries after alert delete.
- Initial Postman **401** resolved via collection variables — no code change.
- **REAL SMTP/Slack provider delivery not verified.**