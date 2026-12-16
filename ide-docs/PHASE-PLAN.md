# LabVault — Phase Plan

**Source of truth:** `PROJECT-REQUIREMENTS.md` (project brief, domain model, business rules, stack, book-guided learning sequence).  
**Status:** Planning only. No code written yet. Each phase below is intentionally abstract; a detailed plan (tasks, files, tests, interview questions) will be written per phase before any implementation begins.

---

## Agreed baseline (from PROJECT-REQUIREMENTS.md)

| Area | Choice |
|------|--------|
| Language | Java 25 |
| Framework | Spring Boot 4 (Spring Framework 7, Jakarta EE 11, Hibernate ORM 7) |
| Build | Maven |
| Database | PostgreSQL |
| Web API | Spring MVC, JSON over HTTP, base path `/api/v1` |
| Persistence | Spring Data JPA / Hibernate |
| Security | Spring Security (filter chain, method security, DB-backed users) |
| Testing | JUnit 5, Spring testing support, AssertJ |
| Out of scope for now | Frontend, microservices, Redis, Kafka, JWT, OAuth, WebFlux/R2DBC, Kubernetes |

**Modern 2026 practices to apply where they fit (not all at once):**

- Java records for request/response DTOs; `var` for local variables where it improves readability.
- Virtual threads considered for blocking I/O workloads only after Chapter 4 (book Chapter 11), configured deliberately — not on by default without measurement.
- Sealed types / pattern matching only where they model domain state machines cleanly (e.g., booking status transitions).
- Type-safe `@ConfigurationProperties` for configuration; secrets never in source control (env vars / `.env`-style local only).
- Flyway or Liquibase for versioned schema migrations before any schema is treated as deployable; `ddl-auto=none` outside the explicit local learning stage.
- Testcontainers for integration tests against a real PostgreSQL-compatible database (testing chapter).
- Consistent error payloads via `@RestControllerAdvice`; no stack traces or internal details to clients.
- Pagination (`Page`/`Slice`) on all collection endpoints once database-backed.
- Optimistic/pessimistic locking or DB constraints for concurrency invariants — never a bare "check then insert".
- OpenAPI documentation only after core endpoints are stable.
- Structured logging and Micrometer metrics in the production-readiness phase.
- Docker Compose for local PostgreSQL + app in the release chapter.

---

## Phase 0 — Project foundation & toolchain verification

**Goal:** Establish a buildable, runnable, empty LabVault application on the agreed stack, with compatibility verified before any feature code.

**Scope (abstract):**
- Verify Java 25 + Maven + Spring Boot 4 compatibility matrix; propose the closest supported combination if the baseline has conflicts.
- Generate/scaffold the Maven project (main application class, `pom.xml` with only the starters needed for Chapter 1).
- Configure `application.yml`/`application.properties` externalized configuration; no committed secrets.
- Version control setup, IDE/editor config, `.gitignore`, README stub.
- Prove the application starts and stops cleanly.

**Exit criteria:** `mvnw spring-boot:run` starts; context loads with no bean failures; the user can explain what happens at startup.

---

## Phase 1 — Spring Boot fundamentals (book Chapter 1)

**Goal:** Make application context, beans, dependency injection, auto-configuration, and configuration concrete in LabVault.

**Scope (abstract):**
- Add one small Spring-managed service/component and observe registration/injection.
- Constructor injection everywhere; no field injection.
- Inspect component scanning vs. explicit `@Bean` configuration.
- Add LabVault-specific configuration with `@ConfigurationProperties` for a real setting.
- Explore starter/dependency tree and auto-configuration influence.
- Startup diagnostics: how to read a failed application context.

**Modern practices:** Configuration vs. secrets separated; avoid Spring-managed beans for objects that don't need container management; distinguish a Spring singleton bean from a globally mutable singleton.

**Exit criteria:** Application starts; user can explain IoC/DI, `ApplicationContext`, beans, component scanning, auto-configuration, starters, `@Configuration`/`@Bean`, `@ConfigurationProperties`, and Maven dependency management.

---

## Phase 2 — REST API foundation (book Chapter 2)

**Goal:** Expose a small, consistent JSON API with thin controllers, DTOs, validation, and exception handling.

**Scope (abstract):**
- Health/introductory endpoint first.
- Controller → service → (temporary in-memory data initially) separation; HTTP concerns stay in controllers.
- Request DTOs and response DTOs; JPA entities never exposed directly.
- `@RequestBody`, `@PathVariable`, `@RequestParam`, path/query/body usage.
- Jakarta Bean Validation at the API boundary; consistent validation-error responses.
- `@RestControllerAdvice` for consistent exceptions; `401`/`403`/`400`/`404`/`201`/`204` chosen by semantics.
- `/api/v1` base path; API contract documented.
- Temporary in-memory data only for isolating web concepts; replaced by database in Phase 3.

**Modern practices:** `PUT` vs `PATCH` semantics defined; `201 Created` with `Location` where useful; null ambiguity avoided (missing vs explicit `null` vs empty); pagination for collections once DB-backed; no stack traces leaked; OpenAPI considered only after stability.

**Exit criteria:** Small set of working JSON endpoints; user can trace an HTTP request through Spring MVC and explain `@Controller` vs `@RestController`, POST/PUT/PATCH, idempotency, status codes, and validation/exception handling.

---

## Phase 3 — Persistence with PostgreSQL (book Chapter 3)

**Goal:** Persist the four core entities (`User`, `Lab`, `Equipment`, `Booking`) in PostgreSQL with intentional relationships and queries.

**Scope (abstract):**
- PostgreSQL connectivity configured outside source code; versioned migrations (Flyway/Liquibase) introduced before the schema is deployable; `ddl-auto=none` for production-like settings.
- `User`, `Lab`, `Equipment`, `Booking` entities with deliberate PKs, unique constraints, non-null columns, FKs; owning sides and cascade/fetch chosen per use case (no blanket `CascadeType.ALL` or eager loading).
- Spring Data repositories; derived finder methods, custom JPQL/native queries where needed; Query By Example only for simple probe searches.
- DTO ↔ entity mapping in a clear, testable way (no direct entity serialization).
- First vertical slice: create and list labs; then equipment with lab relationship.
- Booking creation/retrieval for the authenticated user's own records (temporary dev-only approach before Chapter 4 security; explicitly not authorization).
- Pagination and sorting on list endpoints; `EXPLAIN`-style SQL inspection for key queries.
- Service-layer `@Transactional` boundaries; dirty checking/flush/commit/rollback understood.

**Modern practices:** Lazy fetching preferred; N+1 avoided via fetch joins/entity graphs where measured; DB constraints as final integrity boundary; indexes considered by selectivity; optimistic locking when a use case requires it.

**Exit criteria:** Four entities persisted in PostgreSQL; relationships and repository operations work; pagination/sorting applied; user can inspect generated SQL and explain persistence context, entity states, lazy/eager, `@Transactional`, cascade, and constraints.

---

## Phase 4 — Security & authorization (book Chapter 4)

**Goal:** Server-side authentication and authorization: database-backed users, roles, ownership checks, no privilege escalation.

**Scope (abstract):**
- Spring Security filter chain added; default behavior inspected.
- Role model: `USER`, `ADMIN`.
- Database-backed user lookup (replacing any temporary approach).
- Adaptive password encoder (e.g., bcrypt); no plaintext or reversible password storage.
- Initial authentication mechanism appropriate to the API (session-based first; JWT only after understanding token/expiry/revocation trade-offs — not added merely because tutorials use it).
- Authorization rules for public, authenticated, and admin-only endpoints; method-level security where it clarifies business authorization.
- Ownership enforcement on bookings: a user accesses/cancels only their own bookings (IDOR/BOLA prevention).
- Registration cannot let a user assign `ADMIN`; admins cannot approve their own bookings where the rule applies to the actor.
- CSRF considered deliberately for the chosen client/auth arrangement; not disabled by habit.
- Logout/session/token behavior per chosen mechanism.
- Security tests for allowed and denied operations.

**Modern practices:** Authentication ≠ authorization; role-based + resource/ownership-based authorization; no account-enumeration leakage; CORS and CSRF treated as different controls; TLS/secret/data-at-rest concepts covered conceptually; no logging of passwords/tokens/PII.

**Exit criteria:** Database-backed auth + RBAC + ownership authorization enforced server-side and covered by tests; user can explain the security flow, `401` vs `403`, CSRF, IDOR/BOLA prevention, and session vs JWT trade-offs.

---

## Phase 5 — Booking business workflow

**Goal:** Implement the core business workflow end-to-end: lab creation, equipment registration, browsing, booking requests, admin review, user cancellation.

**Scope (abstract):**
- Lab and equipment management endpoints (admin only).
- Equipment discovery/listing with filters (lab, status, name) and pagination.
- Booking creation: validates eligibility (equipment not in maintenance/retired), start-before-end, existing user/equipment references; stored as `PENDING`.
- Booking state machine: `PENDING → APPROVED/REJECTED/CANCELLED`; arbitrary status changes via generic update rejected; state transitions enforced in the service layer.
- Admin approve/reject endpoints with `reviewedBy`/`reviewedAt` audit fields.
- User booking history (`GET /api/v1/bookings/me`); cancellation of eligible bookings only.
- No endpoint accepting a client-supplied `userId` for listing bookings; current user derived from security context.
- Consistent error responses for invalid transitions, missing resources, and unauthorized actions.

**Modern practices:** Use-case orchestration in services, thin controllers; explicit transaction boundaries for multi-entity mutations; DTOs at API boundaries; validation at the boundary and invariants in the service layer; booking status and equipment status treated as distinct concepts.

**Exit criteria:** The full workflow from §1.4 of PROJECT-REQUIREMENTS.md works end-to-end; all §3.1 initial business rules enforced; tests cover happy paths, validation failures, and authorization failures.

---

## Phase 6 — Concurrency-safe availability (overlapping-booking prevention)

**Goal:** Prevent conflicting approved reservations for the same equipment and overlapping time intervals.

**Scope (abstract):**
- Define the exact conflict meaning (does `PENDING` block other requests?).
- Database-level protection against concurrent requests: transactions with appropriate locking (pessimistic/optimistic) or PostgreSQL constraints (exclusion constraints considered).
- Race-condition handling when two users request the same equipment at nearly the same time.
- Clear conflict responses (`409 Conflict`) to clients.
- Explicit note that a pre-insert availability query is not concurrency-safe; no such claim made.

**Exit criteria:** Overlapping approved bookings cannot be committed even under concurrent requests; conflict scenarios tested; user can explain the locking/constraint choice and trade-offs.

---

## Phase 7 — Production readiness & observability

**Goal:** Make LabVault deployable and operable locally with realistic configuration.

**Scope (abstract):**
- Docker Compose: app + PostgreSQL for local development/testing.
- Profile-based configuration (dev/test/prod); environment variables for secrets; configuration validation at startup.
- Structured logging; Micrometer metrics; health endpoints.
- OpenAPI documentation for stable endpoints.
- Integration tests with Testcontainers against real PostgreSQL.
- Secrets management guidance: nothing committed; `.env` excluded from version control.

**Exit criteria:** Application runs with Docker Compose; config externalized and validated; metrics/health exposed; integration tests pass against real PostgreSQL; user can explain production concerns per §8.

---

## Phase 8 — Consolidation, refactor & interview readiness

**Goal:** Harden, document, and review everything built so far; prepare interview-quality explanations.

**Scope (abstract):**
- Refactor for clarity (no speculative generalization); keep modular monolith boundaries.
- Full test suite run: happy paths, validation, authorization failures, edge cases, concurrency.
- SQL inspection for key use cases; security behavior re-verified.
- `PROJECT-STATUS.md` created and kept current (per §10.7).
- Interview-notes document per milestone: concepts learned, decisions with rationale, Q&A, bugs diagnosed, known limitations, next improvements.
- Definition of done per §11 checked for Chapters 1–4 (and Phase 5–6 outcomes).

**Exit criteria:** Definition of done met; user can explain what/how/why/alternatives/trade-offs/failure cases/testing/production concerns for every feature; ready to begin book Chapter 5+ extensions only when the user reaches them.

---

## Phase dependency order

```
Phase 0 → Phase 1 → Phase 2 → Phase 3 → Phase 4 → Phase 5 → Phase 6 → Phase 7 → Phase 8
```

Do not move to the next phase merely because code compiles; each phase needs a working demonstration and the user's explanation of the concepts learned (per §7 and §10.1).

---

## Next step

Tell me which phase to detail-plan first (recommended: **Phase 0**, since PROJECT-REQUIREMENTS.md §12 says the first implementation task is the minimal Chapter 1 application, and Phase 0 precedes it). I will then write a detailed plan for that phase: tasks, files to create, dependencies, tests, and interview questions — still without writing any application code.