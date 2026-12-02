# Execution plan (approved)

**Time budget (implementation):** 415–510 minutes (increment estimates + 45–60 min buffer), excluding requirements work already spent. Track actuals in [validation.md](validation.md).

## Technology stack

| Component | Choice |
|-----------|--------|
| Java | 21 |
| Spring Boot | **4.0.1** (stable GA; Java 21 compatible) |
| Build | Maven |
| Web | `spring-boot-starter-webmvc` |
| Data | JPA, file H2, Flyway |
| Security | Spring Security (increment 2) |
| Admin | Thymeleaf |
| Mail / Slack | JavaMailSender, RestClient |
| Tests | Boot test starters, Awaitility |
| Optional | Swagger UI (springdoc) — not in critical path |

## Architecture notes (approved corrections)

- **Typed alert criteria fields** (no JSON criteria blob); keyword list mapping TBD in implementation.
- **ReadService** shared by admin MVC and operator REST read controllers (no controller-to-controller calls).
- **Delivery history:** preserve `historicalAlertId` + `alertName`; optional FK to live alert; hard-delete alerts (no soft delete).
- **Processing:** short transactions; external I/O outside DB; event `COMPLETED` only after all planned delivery outcomes persisted; no startup `PROCESSING`→`PENDING` reset.
- **Security:** ingest vs operator by endpoint/method; CSRF not globally disabled; proportionate approach in increment 2.
- **Postman:** built incrementally per REST milestone.

## Increments

| # | Commit theme | Est. (min) |
|---|--------------|------------|
| 0 | Scaffold + process docs | 25–35 |
| 1 | Flyway schema | 35–45 |
| 2 | Security | 35–40 |
| 3 | Event ingest | 40–50 |
| 4 | Alert REST | 40–45 |
| 5 | Matcher + tests | 35–40 |
| 6 | Async processor | 45–55 |
| 7 | Channels REAL/SIMULATED | 40–50 |
| 8 | Admin UI + read APIs | 40–45 |
| 9 | Postman + README polish | 35–45 |

**Cut order if behind:** Swagger → admin styling → Newman CI → merge Flyway files (never cut core APIs, matching, delivery, security, or validation docs).

## Workflow per increment

Implement → critical review → tests → update decisions/validation → propose commit → **wait for approval** before next increment (per agreed process).