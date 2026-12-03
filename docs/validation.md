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

**Local dev (historical):** Intentional disposable reset of `./data/` before verify after V1 amendment during development (see **D69** — not a general operational procedure).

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
| HTTP smoke | Manual PowerShell against running app | Ingest + CSRF + alert CRUD | **Unverified:** earlier note claimed ingest **HTTP 200**; successful ingest is **201** — status not reliably recorded for that ad-hoc run. CSRF cookie **HttpOnly** observed elsewhere; alert POST **401** observed in one PowerShell flow (**cause not confirmed**; integration tests cover CSRF) | Partial |
| Review corrections | Code review D16–D25 | Approved fixes only | Implemented; post-commit fix for D18 DB microsecond alignment | Yes |

### Increment 4 corrective — CSRF status + Postman sync (2026-12-03)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Root cause | Postman + TRACE | CSRF failure returned **401** via secondary `/error` dispatch + `BasicAuthenticationEntryPoint` | Confirmed; operator chain lacked `DispatcherType.ERROR` permit | Documented |
| Fix | `SecurityConfig` | Preserve **403** for missing/invalid CSRF | `dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()` | Yes |
| Postman | Collection test script | Keep `csrfToken` in sync with `XSRF-TOKEN` cookie after rotated `Set-Cookie` | Collection-level sync script added | Yes |
| Real HTTP tests | `OperatorRealHttpSecurityIntegrationTest` | Tomcat + cookie jar: 201/403/401 matrix | **7 tests**, 0 failures | Yes |
| MockMvc regression | `SecurityIntegrationTest` | Unchanged CSRF expectations | Passed in full verify | Yes |
| Full verify | `mvn verify` | All tests green | **121 tests**, 0 failures (2026-12-03); tally **included** Inc 5 matcher tests still **uncommitted** on the branch at that moment | Yes |
| Postman execution | Newman / manual | Updated collection | **Manual Alert Workflow passed** (2026-12-03, running app); Newman **not** run | Yes (manual) |

## Increment 5 — Alert matching

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Unit matrix | `AlertMatcherTest` | M2–M4 rules, 0/1/N matches | Passed | Yes |
| Repository + lazy keywords | `AlertMatchingIntegrationTest` | Keywords loaded inside `@Transactional` read | Passed | Yes |
| Full verify | `mvn verify` | All tests green | **121 tests**, 0 failures (2026-12-03, pre-commit tally) | Yes |
| Commit | `git log` | Milestone on main | **`9b934cc`** `feat: deterministic alert matching engine with tests` | Yes |
| Wiring to ingest/processor | Code review | Matcher only at Inc 5; wired in Inc 6 | Documented | Yes |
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

## Increment 8 — Admin view and read APIs (D58–D68; committed `a975ff1`)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Full verify | `mvn verify` | All tests green | **191 tests**, 0 failures (2026-12-03, mid–Inc 8 review snapshot) | Yes |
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

**Increment 8 commit:** `a975ff1` — `feat: read-only admin view and operator read APIs` (manual commit after agent `git commit` trailer error).

## Increment 9 — Submission readiness (review; uncommitted)

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| HEAD | `git log -1` | Inc 8 on main | `a975ff1` feat: read-only admin view… | Yes |
| Full verify | `mvn clean verify` | 0 failures | **195 tests**, 0 failures (2026-12-03) | Yes |
| Postman JSON syntax | `node JSON.parse(...)` | Well-formed JSON | **postman JSON OK** — syntax only; not Postman schema import validation | Yes |
| Postman execution | Operator manual (2026-12-03) | Collection Runner workflows | **Passed** (import after D68); see Inc 8 manual acceptance | Yes (manual) |
| Disposable startup | `SERVER_PORT=18090`, file H2 `./data/submission-smoke` | Context starts SIMULATED | **Started** in ~3.3s (isolated from default `./data`) | Yes |
| Traceability | `docs/traceability.md` | Req → impl → evidence | Added | Yes |
| README | Review | Reproducibility + limitations | Updated | Yes |
| Hygiene | `git ls-files`, `.gitignore` | No `data/`, `target/`, secrets tracked | `/data/` ignored; no credentials in tracked files | Yes |
| Manual Postman/admin | Operator (2026-12-03) | Inc 8 acceptance | **Passed** (see Inc 8 section; not re-run by Cursor) | Documented |
| Test count note | `mvn clean verify` vs Inc 8 table **191** | Explain delta | **195** after `a975ff1` — **+4** matches added `SecurityIntegrationTest` unsupported read-method cases (4 parameterized invocations per surefire) vs mid-review **191** snapshot; not attributed to other classes without archived surefire | Documented |
| Inc 9 commit | — | Await approval | **Not committed** | N/A |

## Increment 9 — Documentation corrections (D69–D77; uncommitted)

| Check | Action | Result |
|-------|--------|--------|
| D69 Flyway | README + decisions | Immutability + disposable reset only |
| D70 statuses | README | SENT vs SIMULATED vs COMPLETED semantics |
| D71 README | Matching + alert API table | Updated |
| D72 limitations | HTTPS, exactly-once, persistence uncertainty | Updated |
| D73 decisions | CSRF supersession, repositories, keywords | Updated |
| D74 index | Renamed summary; no false itemized claim | Updated |
| D75 traceability | Channel extensibility row | Updated |
| D76 validation | Inc 4 smoke, 121/Inc5, 191/195, Postman distinction | Updated |
| D77 archives | prompt-log, README, traceability | Cursor export included (refreshed); ChatGPT via submission-email link only (no URL in repo); completeness **not** claimed beyond verified artifacts |