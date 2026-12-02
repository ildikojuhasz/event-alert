# Validation evidence

Record commands, outcomes, and notes per increment. Do not claim passes without evidence.

## Increment 0 — Project scaffold

| Check | Command / action | Expected | Actual | Pass? |
|-------|------------------|----------|--------|-------|
| Dependencies resolve | `mvn dependency:resolve` | Exit 0 | Exit 0 | Yes |
| Unit / context test | `mvn verify` | Tests green | 1 test, 0 failures (2026-12-02, post-corrections) | Yes |
| Boot version | Startup log | `4.0.1` | `Spring Boot :: (v4.0.1)` | Yes |
| Java version | `mvn -v` | 21.x | Java 21.0.2 | Yes |
| Default profile startup | `spring-boot:run` (default) | Application starts | **Deferred** to Increment 1 | N/A (deferred) |

### Deferred acceptance (Increment 0 → 1)

- **Default-profile application startup** with file-backed H2, Flyway enabled, and Hibernate `validate` — originally in scope once schema exists (Increment 1).

### Observations (not failures)

- Default Security auto-config emits a **generated dev password** until Increment 2.
- Thymeleaf warns about missing `classpath:/templates/` until Increment 8.

## Increment 1 — Persistence

*(Populated after implementation and `mvn verify`.)*