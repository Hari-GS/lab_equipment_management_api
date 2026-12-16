# LabVault — Project Brief & Incremental Engineering Roadmap

> **Purpose of this file:** This is the source of truth for the AI coding assistant working in this repository. It explains what to build, why it is being built, the technology choices, the learning sequence, the book-to-project mapping, and the engineering standards to follow.
>
> **Project approach:** Build one realistic backend project incrementally while studying *Spring Boot* from the user's book. The book provides the learning sequence and concepts; it is **not** a limit on scope or engineering quality. Extend each chapter with current, practical industry conventions and prepare to explain the implementation in interviews for a developer with approximately **2 years of professional experience**.

---

## 1. Product overview

### 1.1 Product name

**LabVault**

### 1.2 What we are building

LabVault is a backend REST API for managing university laboratory resources and equipment borrowing.

A university can have multiple laboratories. Each laboratory contains equipment. Students and researchers can discover equipment and request to borrow it. Laboratory administrators manage equipment and review borrowing requests. Users must only be able to access and manage their own borrowing records, while administrators have elevated permissions.

The initial deliverable is a **well-structured, secure, database-backed REST API**. It is not initially a frontend application or a distributed system.

### 1.3 Core user types

- **Student / Researcher:** Browse laboratories and equipment, request equipment, view their own bookings, and cancel eligible bookings.
- **Administrator:** Manage laboratories and equipment, review booking requests, and approve or reject requests.
- **System:** Enforces validation, authorization, booking rules, data consistency, and lifecycle transitions.

For the initial version, students and researchers can share a common `USER` role unless a real business requirement later justifies separating them.

### 1.4 Main business workflow

1. An administrator creates a laboratory.
2. An administrator registers equipment and associates it with a laboratory.
3. An authenticated student or researcher browses available equipment.
4. The user submits a booking request for an equipment item and a requested time period.
5. The system validates the request and stores it with a pending status.
6. An administrator reviews the request and approves or rejects it.
7. The user views the status in their own booking history.
8. The user may cancel a booking when its current state and the business rules permit cancellation.

Do not implement the entire workflow in one large change. Build and verify it in the milestones described below.

---

## 2. Initial domain model

Start with four core domain entities. Add supporting entities only when a later milestone requires them.

| Entity | Responsibility |
|---|---|
| `User` | Students, researchers, and administrators; identity, credentials, and role |
| `Lab` | Laboratory details and ownership/administrative context |
| `Equipment` | Equipment details, its laboratory, and lifecycle/availability information |
| `Booking` | A user's request to borrow a specific equipment item for a period |

### 2.1 Relationships

- One `Lab` has many `Equipment` records.
- One `User` can create many `Booking` records.
- One `Equipment` can be associated with many `Booking` records over time.
- One `Booking` belongs to exactly one `User` and one `Equipment`.

Represent these relationships deliberately in JPA. Choose owning sides, foreign keys, cascade behavior, and fetch behavior based on the use case rather than applying `CascadeType.ALL` or eager loading everywhere.

### 2.2 Suggested initial fields

These are a starting point, not an excuse to add every possible field before the first working vertical slice. Refine names and constraints as the implementation evolves.

**User**
- `id`
- `fullName`
- `email` — unique, normalized consistently
- `passwordHash` — never store a raw password
- `role` — initially `USER` or `ADMIN`
- `createdAt`
- `updatedAt`

**Lab**
- `id`
- `name`
- `building`
- `description`
- `createdAt`
- `updatedAt`

**Equipment**
- `id`
- `lab`
- `name`
- `description`
- `assetTag` — unique identifier if appropriate
- `status` — for example, `AVAILABLE`, `MAINTENANCE`, `RETIRED`
- `createdAt`
- `updatedAt`

**Booking**
- `id`
- `user`
- `equipment`
- `startAt`
- `endAt`
- `status` — for example, `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`
- `requestNote` (optional)
- `reviewedBy` (optional administrator reference)
- `reviewedAt` (optional)
- `createdAt`
- `updatedAt`

Use `Instant` or another deliberate Java time type consistently. Define the API's timezone convention (prefer ISO-8601 timestamps with offsets, normalized to UTC for persistence).

### 2.3 Important domain distinctions

- Equipment status and booking status are different concepts. Equipment may be available for use while a particular booking is pending or rejected.
- Do not rely on a single mutable `available` boolean as the complete source of truth for time-based availability.
- A booking request should have an explicit lifecycle. Do not allow arbitrary status changes through a generic update endpoint.
- Do not expose JPA entities directly as API responses.
- Never return password hashes or internal security fields.

---

## 3. Business rules

Implement simple rules first, then introduce more demanding concurrency and scheduling requirements.

### 3.1 Initial rules

1. A user cannot request equipment that is not eligible for booking (for example, equipment under maintenance or retired).
2. A user cannot approve their own booking.
3. Only administrators can create or modify laboratories and register or modify equipment.
4. A normal user can view only their own bookings.
5. A user cannot cancel another user's booking.
6. Only administrators can approve or reject booking requests.
7. A booking must reference an existing user and equipment item.
8. The requested start time must be before the requested end time.
9. A booking must follow valid state transitions. For example, a rejected or cancelled booking must not be approved later unless an explicitly designed workflow allows it.
10. The API must validate input and return consistent, useful error responses.

### 3.2 Introduce overlapping-booking prevention later

A later milestone must prevent conflicting approved reservations for the same equipment and overlapping time intervals.

Do not implement complicated scheduling in the first milestone. When this rule is introduced, consider:
- The exact meaning of a conflict (for example, whether pending requests block other requests).
- Database-level protection against concurrent requests, not just an application-side “check then insert”.
- Transactions and appropriate locking or PostgreSQL constraints where suitable.
- Race conditions when two users request the same equipment at nearly the same time.
- Clear conflict responses to API clients.

The AI assistant must not claim that a simple pre-insert availability query is concurrency-safe.

---

## 4. Technology stack and initial boundaries

### 4.1 Initial stack

Use the following as the starting technology baseline:

| Area | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4 |
| Build | Maven |
| Database | PostgreSQL |
| Web/API | Spring Web / Spring MVC |
| Persistence | Spring Data JPA / Hibernate |
| Security | Spring Security |
| Testing | JUnit 5, Spring testing support, and appropriate test libraries |
| API format | JSON over HTTP |
| API base path | `/api/v1` |

Check the official compatibility and supported-version matrix when creating the project. Do not silently downgrade or substitute versions. If the selected Spring Boot release or a dependency does not support the target Java version, explain the incompatibility and propose the closest supported combination before changing the baseline.

### 4.2 Explicitly out of scope at the beginning

Do **not** introduce these just to make the project look advanced:

- React or another frontend
- Microservices
- Redis
- Kafka
- JWT-based authentication
- OAuth / Google login
- Reactive programming / WebFlux
- R2DBC
- Kubernetes
- Premature generic frameworks or elaborate abstraction layers

Add a technology only when a learning milestone or a concrete requirement justifies it. Start with a modular monolith: one deployable Spring Boot application with clear internal boundaries.

### 4.3 Engineering standards from the beginning

Even while learning, aim for maintainable, production-minded code:

- Use clear package boundaries and consistent naming.
- Prefer constructor injection; avoid field injection.
- Keep controllers thin. Put use-case orchestration in services.
- Keep persistence concerns in repositories.
- Use request and response DTOs; do not bind API input directly to entities.
- Validate input at the API boundary and enforce important invariants in the domain/service layer too.
- Use explicit transaction boundaries for use cases that modify related data.
- Use appropriate HTTP methods and status codes.
- Return consistent error payloads; avoid leaking stack traces or internal exception details.
- Keep secrets and environment-specific configuration out of source control.
- Use database migrations when schema evolution becomes part of the workflow; do not rely on automatic schema mutation in production.
- Write automated tests for business rules and security boundaries, not only happy-path controller tests.
- Avoid unnecessary abstractions. Prefer the simplest design that preserves clear responsibilities and can evolve.

---

## 5. API direction

Use `/api/v1` as the API base path. The endpoint list below is the intended direction; endpoints should be implemented progressively, not all at once.

| Method | Endpoint | Purpose | Access |
|---|---|---|---|
| `POST` | `/api/v1/users` | Register a user | Public registration, with role assignment protected |
| `GET` | `/api/v1/users/{id}` | Get user details | Authenticated; restrict returned data and access |
| `POST` | `/api/v1/labs` | Create a laboratory | Admin |
| `GET` | `/api/v1/labs` | List laboratories | Authenticated or public, decide deliberately |
| `POST` | `/api/v1/equipment` | Register equipment | Admin |
| `GET` | `/api/v1/equipment` | List equipment | Authenticated or public, decide deliberately |
| `GET` | `/api/v1/equipment/{id}` | Get equipment details | Authenticated or public, decide deliberately |
| `GET` | `/api/v1/equipment/search` | Search equipment | Authenticated or public, decide deliberately |
| `POST` | `/api/v1/bookings` | Request equipment | Authenticated user |
| `GET` | `/api/v1/bookings/me` | List current user's bookings | Authenticated user |
| `PATCH` | `/api/v1/bookings/{id}/cancel` | Cancel an eligible booking | Owner, subject to state rules |
| `PATCH` | `/api/v1/bookings/{id}/approve` | Approve a booking | Admin |
| `PATCH` | `/api/v1/bookings/{id}/reject` | Reject a booking | Admin; include as a natural counterpart |

Do not expose an endpoint that lets a client submit an arbitrary `userId` to decide whose bookings to retrieve. Derive the current user from the authenticated security context.

For list/search endpoints, introduce pagination, sorting, filtering, and stable response shapes as the project grows. Avoid returning unbounded collections.

---

## 6. Book-guided learning strategy

The user's Spring Boot book is the **primary conceptual guide**. Follow its chapter order and use LabVault to make each concept concrete. However:

- The book is a reference and learning scaffold, not the full definition of modern Spring engineering.
- Do not blindly copy dated patterns if current Spring Boot, Spring Security, Java, or industry practices have evolved.
- Do not skip a book concept merely because the project can be made to work without understanding it.
- Do not add unrelated advanced technology ahead of the learning sequence.
- For each concept, explain what the book is teaching, how it applies to LabVault, and whether a modern practice adds nuance or differs.
- If the book and current recommended practice differ, explain the difference clearly. Do not silently replace the book's approach.
- Keep implementation incremental: one concept or small coherent group at a time, with a working application after each milestone.

### 6.1 Chapter 1 — Spring Boot fundamentals

**Learning purpose:** Understand how a Spring Boot application starts, how Spring creates and manages objects, and how configuration and auto-configuration reduce manual setup.

**Book topics to cover**
- Spring Boot foundations and project setup.
- Application context and bean creation.
- Auto-configuration.
- Application properties.
- Custom configuration properties.
- Dependency management and starters.

**LabVault implementation**
1. Generate the LabVault Spring Boot project with Maven and the agreed Java/Spring Boot baseline.
2. Add only the dependencies needed for the first milestone.
3. Create the main application class and run the application.
4. Inspect startup behavior and understand the role of the application context.
5. Create a small application service or component and observe how Spring registers and injects it.
6. Explore component scanning and bean registration. Understand when component annotations are suitable and when explicit `@Bean` configuration is useful.
7. Inspect auto-configuration and learn how classpath dependencies and configuration influence it.
8. Add application-level configuration in `application.yml` or `application.properties`.
9. Introduce type-safe custom configuration with `@ConfigurationProperties` when there is a real LabVault setting to configure.
10. Understand Maven dependencies, starters, transitive dependencies, and dependency management.

**Modern engineering additions**
- Distinguish application configuration from secrets. Do not commit passwords, tokens, or production credentials.
- Understand configuration precedence and environment-specific configuration at a conceptual level; deeper profiles and deployment configuration can be expanded in the configuration chapter.
- Learn how to inspect the dependency tree and identify the source of a transitive dependency.
- Avoid creating Spring beans for objects that do not need container management.
- Understand the difference between a Spring-managed singleton bean and a globally mutable singleton object.
- Learn basic startup diagnostics and how to interpret a failed application context.

**Milestone outcome**
- LabVault starts successfully.
- The user can explain the startup process, application context, beans, dependency injection at a basic level, auto-configuration, starters, and externalized configuration.
- No business feature should be built prematurely just to add complexity.

**Chapter 1 interview preparation**
Be ready to explain:
- What problem does Spring solve?
- What is IoC? What is dependency injection?
- What is the Spring IoC container?
- What is the difference between `BeanFactory` and `ApplicationContext` at a high level?
- What is a Spring bean? How is it discovered or registered?
- What is component scanning?
- What is auto-configuration, and how can it be influenced or backed off?
- What is a Spring Boot starter?
- What is the purpose of `@Configuration` and `@Bean`?
- When would you use `@ConfigurationProperties` instead of scattered `@Value` fields?
- How does Maven dependency management work?
- How would you diagnose an application context startup failure?

### 6.2 Chapter 2 — Web and REST APIs

**Learning purpose:** Understand how HTTP requests enter a Spring MVC application, how controllers handle them, how dependencies are supplied, and how to design a useful REST API.

**Book topics to cover**
- REST controllers.
- JSON-based APIs.
- Constructor-based dependency injection.
- Request and response handling.
- API versioning.
- Null-safe application development.

**LabVault implementation**
1. Create the first small controller and verify a JSON response.
2. Create a health or introductory endpoint before implementing domain operations.
3. Introduce a controller-service separation. Keep HTTP concerns in controllers and business use cases in services.
4. Implement the first LabVault read endpoints in a controlled way, initially using temporary in-memory data if that helps isolate the web concepts.
5. Add request DTOs for incoming data and response DTOs for outgoing data.
6. Practise path variables, query parameters, request bodies, and appropriate HTTP headers.
7. Use constructor injection for controller-to-service dependencies.
8. Introduce request validation using Jakarta Bean Validation annotations and a clear validation-error response.
9. Implement consistent exception handling with `@RestControllerAdvice` and suitable exception types.
10. Use `/api/v1` consistently and document the API contract.
11. Replace temporary data with database-backed behavior only when the data-access chapter is reached.

**Modern engineering additions**
- Understand HTTP semantics: safe methods, idempotency, resource creation, partial updates, and status codes.
- Use `201 Created` for successful resource creation where appropriate, including a `Location` header when useful; use `200 OK`, `202 Accepted`, `204 No Content`, and client-error statuses according to the actual operation.
- Choose `PUT` versus `PATCH` based on replacement versus partial modification semantics. Do not use `PATCH` as a generic verb for every update without defining the contract.
- Keep API response structures consistent. Do not expose Java exception messages or stack traces.
- Use pagination for collection endpoints as they become database-backed.
- Avoid null ambiguity: distinguish missing fields, explicit `null`, empty values, and default values in update requests.
- Make validation errors actionable without exposing sensitive internals.
- Consider API documentation with OpenAPI when the core endpoints are stable.
- Avoid premature API versioning complexity; consistently use the agreed `/api/v1` route.

**Milestone outcome**
- LabVault exposes a small set of working JSON endpoints.
- The user can trace the HTTP request-response lifecycle through Spring MVC.
- Controllers are thin, DTOs define the API contract, validation and exception handling are predictable, and constructor injection is used.

**Chapter 2 interview preparation**
Be ready to explain:
- What happens after an HTTP request reaches a Spring Boot application?
- What is the role of `DispatcherServlet`?
- What is the difference between `@Controller` and `@RestController`?
- How do `@RequestBody`, `@PathVariable`, and `@RequestParam` differ?
- Why use DTOs instead of exposing entities?
- Why prefer constructor injection over field injection?
- What is the difference between `POST`, `PUT`, and `PATCH`?
- Which HTTP status code would you return for create, read, update, delete, validation failure, unauthenticated access, and forbidden access?
- What makes an operation idempotent?
- How should validation and exceptions be handled consistently?
- How would you design pagination and filtering for an equipment endpoint?
- What are the risks of returning an unbounded list?

### 6.3 Chapter 3 — Data access

**Learning purpose:** Persist LabVault data in PostgreSQL and understand how Java domain objects map to relational tables, how repositories access data, and how to query efficiently.

**Book topics to cover**
- Entity classes and POJOs.
- Spring Data JPA configuration.
- Repositories.
- Declarative queries.
- Derived finder methods.
- Sorting and pagination/limiting.
- Query By Example.
- Custom JPA queries.

**LabVault implementation**
1. Add PostgreSQL connectivity and configure it outside hardcoded source values.
2. Decide and document the schema-generation/migration approach. Use automatic schema creation only for an explicitly local learning stage; introduce versioned migrations before treating the schema as deployable.
3. Create the initial `User`, `Lab`, `Equipment`, and `Booking` entities.
4. Map primary keys, unique constraints, non-null columns, and foreign-key relationships deliberately.
5. Configure entity relationships and understand owning sides and join columns.
6. Create Spring Data repositories for the entities.
7. Implement a first vertical slice: create a laboratory and retrieve laboratories from PostgreSQL.
8. Add equipment creation and listing, including its relationship to a lab.
9. Introduce DTO-to-entity mapping in a clear, testable manner.
10. Implement booking creation and retrieval for the authenticated user's own records (the security context will be fully integrated in Chapter 4; before then, use a clearly temporary development approach and do not mistake it for authorization).
11. Practise derived query methods and understand when method names become difficult to maintain.
12. Add pagination and sorting to list endpoints.
13. Use JPQL or custom repository queries for queries that need them.
14. Explore Query By Example as a suitable tool for simple probe-based searches, not as the default answer to every search requirement.
15. Inspect generated SQL and understand the queries Hibernate actually executes.

**Modern engineering additions**
- Understand relational modelling, normalization, primary keys, foreign keys, unique constraints, nullability, and indexes.
- Understand entity lifecycle states and the persistence context.
- Learn lazy versus eager fetching, the N+1 query problem, fetch joins/entity graphs, and why broad eager relationships are risky.
- Define transaction boundaries at the service/use-case level. Understand what `@Transactional` does and does not guarantee.
- Understand dirty checking, flush, commit, rollback, and propagation at an interview-appropriate level.
- Avoid serializing bidirectional entities directly; it can cause recursion, accidental data exposure, and uncontrolled database access.
- Understand optimistic locking and when concurrency control is needed. Apply it when a concrete use case requires it.
- Use database constraints as a final integrity boundary; application validation alone is not sufficient for all invariants.
- Understand index trade-offs: read performance, write cost, selectivity, and query plans.
- Learn to inspect SQL and use PostgreSQL `EXPLAIN` / `EXPLAIN ANALYZE` safely on representative queries.
- Introduce Flyway or Liquibase for repeatable, versioned schema changes before deployment.
- Add integration tests against a real PostgreSQL-compatible environment when practical; Testcontainers can be introduced in the testing chapter.

**Milestone outcome**
- LabVault persists its four core entities in PostgreSQL.
- Relationships and repository operations work.
- DTOs separate the persistence model from the API.
- Queries, sorting, pagination, and transaction boundaries are understandable and intentional.

**Chapter 3 interview preparation**
Be ready to explain:
- What is ORM? What does JPA specify, and what does Hibernate provide?
- What is the difference between an entity, DTO, and POJO?
- What is the persistence context / first-level cache?
- What are entity lifecycle states?
- What is lazy loading? What is eager loading? What is the N+1 problem?
- How do derived query methods work?
- When would you use JPQL, a native query, or a derived query?
- What is the difference between `Page`, `Slice`, and an unpaged collection?
- What does `@Transactional` do? Where should it generally be placed?
- What are dirty checking, flush, commit, and rollback?
- What is cascade behavior, and why can broad cascading be dangerous?
- What is the purpose of database indexes and constraints?
- How would you diagnose a slow query?
- How would you prevent duplicate or inconsistent data?
- How would you model one-to-many and many-to-one relationships?

### 6.4 Chapter 4 — Spring Security

**Learning purpose:** Secure LabVault so that users can authenticate and perform only the operations allowed by their roles and ownership. Understand the difference between proving identity and granting permission.

**Book topics to cover**
- Spring Security foundations.
- Adding Spring Security to the project.
- Custom users and security policies.
- Replacing hardcoded users with database-backed users.
- Securing routes and HTTP methods.
- CSRF.
- Method-level security.
- OAuth 2.1 and Google authentication.
- TLS and data-at-rest protection.

**LabVault implementation**
1. Add Spring Security and inspect the default behavior it introduces.
2. Understand the security filter chain and how requests are evaluated before reaching controllers.
3. Define the initial role model: `USER` and `ADMIN`.
4. Implement database-backed user lookup through the appropriate Spring Security integration.
5. Store passwords using a suitable adaptive password encoder. Never store plaintext passwords or reversible password encryption.
6. Implement the initial authentication approach appropriate to the API and the learning sequence. Do not add JWT merely because it is common in tutorials; first understand the security model and the trade-offs.
7. Configure authorization rules for public, authenticated, and administrator-only endpoints.
8. Secure HTTP methods and routes, not just the frontend or UI.
9. Enable method-level security where it makes business authorization clearer.
10. Implement ownership checks for bookings. A user must not access or cancel another user's booking by changing an ID in the URL.
11. Ensure a normal user cannot assign themselves the `ADMIN` role during registration or profile updates.
12. Ensure only administrators can approve or reject requests, and prevent an administrator from approving their own booking if that rule applies to the actor.
13. Implement and test logout/session/token behavior according to the chosen authentication mechanism.
14. Understand CSRF protection and decide whether it applies to the chosen client/authentication arrangement. Do not disable CSRF by habit.
15. Add security tests for both allowed and denied operations.

**Authorization rules to verify**
- Anonymous visitors cannot access protected booking data.
- A normal user can create a booking for themselves.
- A normal user can view only their own bookings.
- A normal user cannot access or cancel another user's booking.
- A normal user cannot create labs or register equipment.
- A normal user cannot approve or reject bookings.
- An administrator can manage labs and equipment.
- An administrator can review and decide booking requests.
- A user cannot elevate privileges by manipulating request JSON.
- All denied requests return the correct `401 Unauthorized` or `403 Forbidden` behavior for the configured authentication scheme.

**Modern engineering additions**
- Understand authentication versus authorization.
- Understand the filter chain, `SecurityFilterChain`, `Authentication`, `SecurityContext`, `UserDetailsService` (where applicable), password encoders, and method security.
- Learn the difference between role-based authorization and resource/ownership-based authorization.
- Treat object-level authorization as a first-class requirement. Prevent IDOR/BOLA vulnerabilities by checking access to the actual resource, not trusting a client-supplied identifier.
- Do not rely only on hiding UI controls or checking roles in a controller.
- Avoid returning whether an email exists or exposing account details unnecessarily during authentication.
- Understand session-based authentication versus bearer-token authentication, including CSRF implications. Select the simplest secure approach for the current API client and explain the decision.
- Treat CORS and CSRF as different controls. Configure CORS only for known client origins when a browser client is introduced.
- Understand TLS in transit, secure secret management, and database/storage encryption at rest at a conceptual and operational level.
- OAuth 2.1 / Google login should be an extension milestone, not a prerequisite for the core user/role/ownership model.
- JWT should be introduced only after understanding token validation, expiry, refresh/revocation trade-offs, key management, and stateless authorization.
- Never log passwords, access tokens, session identifiers, or sensitive personal data.

**Milestone outcome**
- LabVault has database-backed authentication and role-based plus ownership-based authorization.
- Security is enforced server-side and covered by tests.
- The user can explain the request security flow and defend the authentication and authorization design.

**Chapter 4 interview preparation**
Be ready to explain:
- Authentication versus authorization.
- How does Spring Security process an incoming request?
- What is `SecurityFilterChain`?
- What are `Authentication` and `SecurityContext`?
- What is the role of `UserDetailsService` in a username/password setup?
- Why use a password encoder? Why is hashing different from encryption?
- What is the difference between `401` and `403`?
- What are roles and authorities?
- What is method-level security?
- What is CSRF, and when does it matter?
- How are CORS and CSRF different?
- What is IDOR/BOLA, and how does ownership-based authorization prevent it?
- Why is checking only a user's role insufficient for private resources?
- Session-based authentication versus JWT: what are the trade-offs?
- How would you prevent a user from making themselves an administrator?
- How would you test that one user cannot access another user's booking?
- How would you secure secrets, TLS traffic, and sensitive data at rest?

---

## 7. Incremental delivery plan for the first four chapters

The original learning estimate is approximately **7–10 days** for the first four chapters' practical implementation. Treat this as a planning estimate, not a deadline that overrides understanding or testing.

| Stage | Focus | Expected result |
|---|---|---|
| 1 | Project setup and Chapter 1 | App starts; understand context, beans, auto-configuration, and configuration |
| 2 | Chapter 2 REST foundation | Small JSON API with controller/service separation, DTOs, validation, and error handling |
| 3 | Chapter 3 persistence | PostgreSQL-backed entities, repositories, relationships, queries, and pagination |
| 4 | Chapter 4 security | Database-backed authentication, roles, ownership checks, and security tests |
| 5 | Consolidation | Refactor, test, inspect SQL and security behavior, document decisions, practise explaining the system |

Do not move forward merely because code compiles. Each stage should have a working demonstration and a short explanation of the concepts learned.

---

## 8. Interview-readiness standard for every feature

This project is also a practical interview-preparation environment for a developer with around two years of experience. For every feature, the user should be able to explain:

1. **What:** What requirement does this feature solve?
2. **How:** How does the request flow through the application?
3. **Why:** Why was this design or technology selected?
4. **Alternatives:** What other reasonable approaches exist, and why were they not selected?
5. **Trade-offs:** What are the performance, security, maintainability, and complexity trade-offs?
6. **Failure cases:** What happens with invalid input, missing data, duplicate requests, database failures, or concurrent requests?
7. **Testing:** How is the behavior tested, including negative and boundary cases?
8. **Production concerns:** What would need to change before real users and production traffic?

For each completed milestone, maintain a concise interview-notes document or section containing:
- Concepts learned.
- Important implementation decisions and their rationale.
- Common interview questions with the user's own answers.
- Bugs encountered and how they were diagnosed.
- Known limitations and the next improvement.

Do not claim that the user has mastered a topic just because the AI generated an implementation. Ask the user to explain key decisions and use short review questions when useful.

---

## 9. Future book chapters and project extensions

The following mapping is a provisional forward plan based on the book's chapter index. Do not implement these now. Revisit each item when the user reaches the corresponding chapter and verify current tooling and practices at that time.

| Book chapter | Planned LabVault extension |
|---|---|
| Chapter 5 — Testing | Unit, service, controller, repository, integration, and security tests; introduce Testcontainers for realistic database tests |
| Chapter 6 — Configuration | Development/test/production configuration, environment variables, secret handling, and configuration validation |
| Chapter 7 — Releasing | Dockerize LabVault and run the application with PostgreSQL using Docker Compose |
| Chapter 8 — Native | Experiment with GraalVM native images and AOT; measure startup, memory, and compatibility trade-offs |
| Chapter 9 — Reactive controllers | Build a small, isolated reactive equipment-availability API experiment; compare with Spring MVC |
| Chapter 10 — Reactive data | Experiment with R2DBC in a separate module or branch; do not mix blocking JPA and reactive data access carelessly |
| Chapter 11 — Virtual threads | Introduce virtual threads and test concurrent request behavior; understand blocking I/O implications |
| Chapter 12 — Kafka | Publish booking lifecycle events and create a notification consumer; introduce event delivery and failure handling |
| Chapter 13 — Observability | Add structured logging, metrics with Prometheus, Grafana dashboards, and distributed tracing |
| Chapter 14 — Spring AI | Add an AI-powered laboratory equipment discovery assistant with clear data access and safety boundaries |
| Chapter 15 — Spring Boot 4 | Review the book's Spring Boot 4 material and apply relevant migration, API, and framework changes |

Future extensions should preserve a coherent modular monolith unless a measured requirement justifies a separate service. Kafka, reactive programming, native images, and AI are learning extensions—not mandatory architecture decorations.

---

## 10. Instructions for the AI IDE assistant

These instructions govern how an AI coding assistant should collaborate in this repository.

### 10.1 Work incrementally

- Treat this file as the project brief and roadmap.
- Work on the **current chapter and current milestone only**, unless the user explicitly asks to look ahead.
- Before making a change, identify the learning concept it supports and the LabVault requirement it implements.
- Make small, reviewable changes. Avoid generating the entire application in one response.
- Do not create future-chapter infrastructure prematurely.
- After each meaningful change, explain what changed, why it is needed, and how the user can verify it.

### 10.2 Teach while implementing

For each new concept:
1. Explain the concept in beginner-friendly but technically accurate terms.
2. Explain where it fits in Spring / Java / HTTP / PostgreSQL.
3. Show how LabVault needs it.
4. Implement the smallest useful example.
5. Explain important annotations, classes, methods, and control flow.
6. Give the user a chance to run and inspect it.
7. Ask a few targeted interview-style questions when appropriate.

Assume the user can already build full-stack applications and has approximately two years of software development experience, but is learning Spring Boot and system-level backend concepts in a structured way. Do not explain every basic programming concept as if the user has never coded. Do explain unfamiliar framework behavior and underlying mechanisms carefully.

### 10.3 Respect the book without being limited by it

For every chapter concept:
- Map it to the relevant book chapter and topic.
- Preserve the book's terminology where possible.
- Add current industry practices when they materially improve correctness, security, performance, maintainability, or interview readiness.
- Clearly label material as **Book concept**, **Modern practice**, or **Additional interview depth** when the distinction matters.
- If a book example is outdated or unsuitable for the selected framework version, explain why and show the current equivalent.
- Do not assume the book covers every skill expected of a two-year backend engineer.

### 10.4 Code quality expectations

- Prefer readable, idiomatic Java and current Spring conventions supported by the selected versions.
- Use constructor injection.
- Keep controllers focused on HTTP concerns.
- Keep business logic out of controllers and repositories.
- Use DTOs at API boundaries.
- Validate untrusted input.
- Enforce authorization on the server.
- Use transactions intentionally.
- Avoid premature abstractions, speculative generalization, and unnecessary design patterns.
- Do not introduce Lombok or other dependencies without explaining the benefit and trade-off.
- Do not silently add libraries or change the agreed stack.
- Do not swallow exceptions or return fake success responses.
- Do not use in-memory placeholders once a milestone requires real persistence.
- Do not hardcode secrets or production configuration.
- Keep the README and relevant documentation aligned with the actual implementation.

### 10.5 Tests and verification

- Add tests alongside features rather than postponing all testing.
- Include happy paths, validation failures, authorization failures, and important edge cases.
- Run the relevant Maven tests and report the actual result.
- Do not claim tests passed unless they were run and passed.
- If a command cannot be run in the environment, say so and provide the exact command for the user.
- Never weaken or delete a test simply to make the build pass without explaining the underlying issue.

### 10.6 Decision-making and communication

Before a significant architectural choice:
- State the problem.
- Present the recommended approach.
- Briefly mention viable alternatives and trade-offs.
- Ask for confirmation if the choice changes the agreed stack, project scope, or architecture.

When requirements are ambiguous, ask one focused question rather than inventing business behavior. For small, reversible implementation details, choose a sensible default and document it.

### 10.7 Keep project progress visible

Maintain a lightweight `PROJECT-STATUS.md` (create it when implementation begins) with:
- Current chapter and milestone.
- Completed concepts and features.
- Tests run and their results.
- Decisions made.
- Known issues.
- Next small task.

Update it as work progresses. Do not mark a chapter complete until its practical outcome and interview topics have been reviewed.

---

## 11. Definition of done for the initial four chapters

The first four chapters are complete when all of the following are true:

### Chapter 1
- [ ] The application builds and starts with the agreed toolchain.
- [ ] The user can explain the application context, bean registration, dependency injection, auto-configuration, starters, and configuration.
- [ ] Configuration is externalized appropriately and no secrets are committed.

### Chapter 2
- [ ] The API has a consistent `/api/v1` base path.
- [ ] Controllers, services, request DTOs, and response DTOs have clear responsibilities.
- [ ] Request validation and consistent exception handling are implemented.
- [ ] HTTP methods and status codes are chosen intentionally.
- [ ] The user can explain the Spring MVC request lifecycle.

### Chapter 3
- [ ] PostgreSQL is connected.
- [ ] The four core entities and relationships are mapped intentionally.
- [ ] Repositories and representative queries work.
- [ ] Pagination/sorting are applied to suitable collection endpoints.
- [ ] Transaction boundaries and fetch behavior are understood.
- [ ] The user can inspect the SQL generated for key use cases.

### Chapter 4
- [ ] Authentication uses database-backed users.
- [ ] Passwords are stored using a suitable password hashing/encoding strategy.
- [ ] Role-based authorization is implemented.
- [ ] Booking ownership is enforced server-side.
- [ ] Users cannot elevate their own privileges.
- [ ] Admin-only operations are protected.
- [ ] Security tests prove both allowed and denied access behavior.
- [ ] The user can explain authentication, authorization, CSRF, the filter chain, and IDOR/BOLA prevention.

### Overall
- [ ] The application remains a clear modular monolith.
- [ ] The first four chapters have been implemented incrementally, not generated as one opaque code dump.
- [ ] The user can explain the main design decisions and trade-offs in an interview.
- [ ] The actual implementation and documentation agree.

---

## 12. First task when opening this repository

**Do not generate the whole project immediately.**

Start by:
1. Reading this `PROJECT-REQUIREMENTS.md` completely.
2. Inspecting the repository to determine whether it is empty or already contains code.
3. Reporting the current state and identifying the first Chapter 1 milestone.
4. Checking the Java, Maven, and Spring Boot compatibility for the agreed baseline.
5. Proposing the minimal project structure and dependency list.
6. Waiting for the user's go-ahead before making broad changes.

The first implementation task is **Chapter 1, Milestone 1: create and run the minimal LabVault Spring Boot application**.
