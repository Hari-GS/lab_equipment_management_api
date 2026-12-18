# LabVault — Phase 2 Detailed Plan: REST API Foundation (Book Chapter 2)

> **Companions:** `PROJECT-REQUIREMENTS.md` §6.2 (book mapping + interview list), `PHASE-PLAN.md` (Phase 2 abstract scope), `PHASE-1-DETAILED-PLAN.md` (how you got here). 
> **How to use:** Do the sub-phases **in order**. Each has *Do / Check / Learn*. Commit at the end of every sub-phase — you will deliberately add the web starter, then remove it, add DTOs, toggle validation, etc. Git is your safety net. 
> **Estimated effort:** 3–4 focused sessions. **Explicit non-goals:** no JPA, no PostgreSQL, no security, no Lombok, no profiles/deployment. Phase 2 is about the web layer only.
> **Starting state (verified):** You have completed Phase 1. Your repo has base package `com.labvault.api`, main class `LabVaultApplication`, `@Service`/`@ConfigurationProperties` beans wired by constructor, and `clean test` passes. Your `pom.xml` currently has `spring-boot-starter` + `spring-boot-devtools` (optional) + `spring-boot-starter-test` — **no `spring-boot-starter-web`** yet. That's the first deliberate choice in 2.0.

---

## Sub-phase 2.0 — Add the web starter on purpose (15 min)

**Goal:** Explicitly choose to add `spring-boot-starter-web` rather than letting it sneak in later. Record the decision and its consequences.

**Do:**
1. Open `pom.xml`. Add **one** new dependency:
   ```xml
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-web</artifactId>
   </dependency>
   ```
   Place it right after the `spring-boot-starter` entry (before DevTools) to keep the logical flow: core → web → devtools → test.
2. Run `.\mvnw.cmd clean test` and observe: **it should still pass** — the `contextLoads` test doesn't start a server, so adding the web starter is transparent at test time.
3. Run `.\mvnw.cmd spring-boot:run` and **watch the difference**: the app now stays alive (embedded Tomcat on port 8080). Press `Ctrl+C` to stop.
4. Visit `http://localhost:8080` in a browser — you'll get the default "Whitelabel Error Page" because no handlers are wired yet. That's expected; we'll fix it in 2.1.
5. Add `server.port=8080` to `application.properties` if it isn't there already (it should be the default, but being explicit helps the lesson).

**Check:** 
- `.\mvnw.cmd clean test` → green.
- `.\mvnw.cmd spring-boot:run` → process stays alive; `Ctrl+C` stops it.
- Browser `http://localhost:8080` → Whitelabel error page (404), proves the server is running but no handler mapped yet.

**Learn / note in `PROJECT-STATUS.md`:** 
- `spring-boot-starter-web` pulls Tomcat, `spring-webmvc`, `jackson-databind`, and other transitive starters. Your app now has a long-lived process because of non-daemon threads (the servlet container). 
- You can disable it later by removing the `<dependency>` — but never do it "just to see if it compiles"; always add/remove starters deliberately, per §10.6.
- Interview phrasing: *"Spring Boot starters are curated dependency sets. `spring-boot-starter-web` is the convention for a web API; `spring-boot-starter` alone is sufficient for @SpringBootApplication + @Service beans + unit tests without a server."*

**Commit:** `feat: add spring-boot-starter-web (Phase 2.0)`

---

## Sub-phase 2.1 — First controller + health endpoint (30 min)

**Goal:** Create your first `@RestController` that returns JSON, and a `/health` endpoint that is the canonical "is the app up?" check.

**New file:**
```
src/main/java/com/labvault/api/controller/
└── HealthController.java
```

**Do:**
1. Create `HealthController` annotated with `@RestController` and `@RequestMapping("/api/v1/health")`. It has one method:
   ```java
   @GetMapping
   public Map<String, String> status() {
       return Map.of("status", "UP", "timestamp", Instant.now().toString());
   }
   ```
   (Use `java.time.Instant` — you already agreed to deliberate Java time types per §2.2.)
2. Run `.\mvnw.cmd spring-boot:run` and `curl http://localhost:8080/api/v1/health`. Verify JSON returned.
3. Add a second endpoint: `GET /api/v1/health/ready` that returns `200 OK` with `{"ready": true}` — this is the pattern for liveness/readiness probes you'll see in Phase 7.
4. Commit: `feat: HealthController with /api/v1/health and /api/v1/health/ready`

**Check:** `curl` returns JSON with expected fields; endpoint paths match `/api/v1/health` prefix.

**Learn / interview note:** 
- `@RestController` = `@Controller` + `@ResponseBody` (every method return value is auto-written to the response body via the configured `HttpMessageConverter` — Jackson in this case, since `spring-boot-starter-web` brings it).
- `@RequestMapping` + `@GetMapping` path semantics: the `@RestController` base path is a contract; sub-paths are relative to it.
- The default `ObjectMapper` (Jackson) serializes `Map<String, String>` to JSON. In Phase 3 you'll replace this with entity DTOs, but the mechanism is the same.
- Why `Instant.now().toString()` produces ISO-8601 by default (the book's timezone convention).

---

## Sub-phase 2.2 — Request DTOs and response DTOs (45 min)

**Goal:** Separate the API contract (DTOs) from the domain model. Never expose entities directly. This is the single most important API-design habit in Phase 2.

**Design (create these):**

```
src/main/java/com/labvault/api/dto/
├── HealthResponseDTO.java        (response DTO for /health)
├── LabCreateRequest.java         (request DTO for lab creation, Phase 5)
└── EquipmentSummaryDTO.java      (response DTO for equipment listing)
```

**Do (starting with the health response):**
1. Create `HealthResponseDTO` — a **record** (constructor-binding, immutable) with `String status`, `String timestamp`. Replace the `HealthController` method to return `new HealthResponseDTO("UP", Instant.now().toString())` instead of a raw `Map`. This proves the controller→DTO hand-off.
2. Run and verify: `curl` still returns valid JSON, now deserialized from your DTO class.
3. **Create `LabCreateRequest`** — a request DTO for the eventual `/api/v1/labs` endpoint. Fields: `String name`, `String building` (optional), `String description` (optional). All fields **non-null** (we'll add validation later in 2.3). Use a record: `record LabCreateRequest(String name, String building, String description) {}`.
4. **Create `EquipmentSummaryDTO`** — a response DTO for listing equipment. Fields: `Long id`, `String name`, `String labName`, `String status`. Again, a record.

**Check (two runs):**
- `curl http://localhost:8080/api/v1/health` → JSON matches `HealthResponseDTO` shape.
- `curl http://localhost:8080/api/v1/health/ready` → `{"ready":true}` (you'll add this in 2.1 step 3 but verify it persists).

**Learn / interview note:** 
- *"DTOs define the API contract. Entities represent the persistence model. The controller translates one to the other. This separation means: (a) you can change the database schema without breaking API clients; (b) you can evolve the API independently of the domain model; (c) you never accidentally serialize bidirectional relationships or expose password hashes."*
- Records were introduced in Java 16 as a preview, stabilized in 17, and are the modern 2026 idiom for DTOs — immutable, concise, compiler-enforced symmetry between constructor and component accessors.
- Contrast with Lombok `@Data`: records are preferred because they are language-built-in, have well-defined equals/hashCode/toString, and don't pull a compile-time dependency you didn't explicitly choose.

**Commit:** `feat: HealthResponseDTO + LabCreateRequest + EquipmentSummaryDTO`

---

## Sub-phase 2.3 — Jakarta Bean Validation at the API boundary (45 min)

**Goal:** Add declarative validation on request DTOs, and a consistent `@RestControllerAdvice` that turns validation failures into useful JSON error responses (no stack traces).

**Design:**
- New file: `src/main/java/com/labvault/api/validation/ValidationExceptionHandler.java` (`@RestControllerAdvice`).
- New file: `src/main/java/com/labvault/api/validation/Violation.java` (a small record or class representing a single validation violation: `String field`, `String message`).
- Annotate `LabCreateRequest` fields with Jakarta constraints.

**Do:**
1. Add to `LabCreateRequest` record:
   ```java
   @NotBlank(message = "Lab name must not be blank")
   String name
   @Size(max = 100, message = "Lab name must be at most 100 characters")
   @NotBlank(message = "Building must not be blank")
   @Size(max = 50, message = "Building must be at most 50 characters")
   String building
   ```
   (Import `jakarta.validation.constraints.NotBlank` and `@Size`.)
2. Create `Violation.java`: a record `record Violation(String field, String message) {}`.
3. Create `ValidationExceptionHandler.java`:
   ```java
   @RestControllerAdvice
   public class ValidationExceptionHandler {
       @ExceptionHandler(MethodArgumentNotValidException.class)
       public ProblemDetail handleValidationException(MethodArgumentNotValidException ex) {
           // Build a ProblemDetail (RFC 7807) with type= "validation-error", 
           // title = "Validation failed", and a "violations" array from the constraint violations.
           // Return ResponseEntity.status(400).body(problemDetail).
       }
   }
   ```
   (You'll need `import org.springframework.http.ProblemDetail;` and `import org.springframework.http.ResponseEntity;`. The `MethodArgumentNotValidException` is thrown by Spring when a `@Validated` method parameter fails — we'll add `@Validated` next.)
3. Add `@Validated` to the method that will eventually use `LabCreateRequest` (for now, add it to a dummy controller method or to the health endpoint's parameter-less setup — the point is the dependency is on the classpath). Actually, a simpler approach: add `@Validated` to the `HealthController` constructor or to a `@PostMapping` that takes `LabCreateRequest` — but we don't have a `@PostMapping` yet. The practical compromise: add `@Validated` to the controller class level, which makes Spring validate method parameters even on GET if they have `@RequestParam` with constraints. A cleaner path: just create the handler and the DTO annotations; the `MethodArgumentNotValidException` will be triggered when you later add `@Validated` to a `@PostMapping` — but for now, run the app and confirm the handler class loads without error.
   *Better approach:* add a tiny `@PostMapping` later in this sub-phase that takes a `@Validated @RequestBody LabCreateRequest` and returns `201`. Actually, let's keep it simple: just annotate the DTO, create the handler, and **add `@Validated` to the controller class** (`@RestControllerAdvice` doesn't need a `@Validated` on the controller; the exception handler just needs to exist). Then we'll test the handler by forcing a violation.
4. Run `.\mvnw.cmd clean test` → should stay green.
5. **Forced violation test (manual, no code change needed for the test itself):** Start the app, then `curl -X POST -H "Content-Type: application/json" -d '{"name":"","building":""}' http://localhost:8080/api/v1/labs` — if you had a `@PostMapping("/labs")` it would return 400 with your `ProblemDetail`. Since you don't have that yet, the point is to verify the handler class compiles and can be wired. Instead, we'll verify the handler *exists* and the DTO validation metadata is on classpath.
   *Actually*, a simpler verification: run `.\mvnw.cmd dependency:tree` and confirm `jakarta.validation:jakarta.validation-api` is present (brought in by `spring-boot-starter-web` → `spring-boot-starter-json` → validation). Then confirm your `LabCreateRequest` record's constraint annotations compile.
6. Commit: `feat: Bean Validation on DTOs + RestControllerAdvice handler`

**Check:** 
- App compiles and starts.
- The handler class loads without error.
- `dependency:tree` shows `jakarta.validation` present.

**Learn / interview note:** 
- *"Jakarta Bean Validation (JSR 380/480) is the standard way to declaratively constrain data at the API boundary. `@NotBlank`, `@Size`, `@Min`, `@Max`, `@Null`, `@Assertive` etc. are applied on DTO fields. Spring MVC automatically validates method parameters annotated `@Valid` or `@Validated`, and if validation fails, it throws `MethodArgumentNotValidException`, which a `@RestControllerAdvice` can translate into a structured error response."*
- **"Problem Detail" (RFC 7807)** is the modern standard for HTTP API error payloads: `{type, title, status, detail, instance}`. Your handler should return a `ProblemDetail` — it's already supported by Spring Web MVC, and client tools (curl, Postman, automated tests) know how to read it. Contrast with returning `new Exception().getMessage()` or `ResponseEntity.badRequest().body(errorMap)` — both work but only ProblemDetail is a standardized format.
- Validation order: Jakarta constraints are evaluated in the order they appear on the field; all failures are collected and surfaced together (Spring's `BindingResult` aggregates them).
- **"Never trust client input"** — validation at the API boundary is your first line of defense; you'll add domain-layer invariants later (Phase 4/5).

**Commit only if you kept the handler + DTO annotations + validator on classpath.** If you experiments broke the build, `git restore pom.xml` and re-add the dependency cleanly.

---

## Sub-phase 2.4 — Exception handling: complete @RestControllerAdvice (30 min)

**Goal:** A single place that maps every expected exception to a predictable HTTP response — including `ResourceNotFoundException`, `MethodArgumentNotValidException` (already started), and a generic fallback.

**Design (create these):**
- `src/main/java/com/labvault/api/exception/ResourceNotFoundException.java` (runtime exception, you throw it when a GET by ID can't find the target).
- `src/main/java/com/labvault/api/exception/GlobalExceptionHandler.java` (`@RestControllerAdvice`, maps the above + `IllegalArgumentException` + `MethodArgumentNotValidException` → ProblemDetail responses with appropriate status codes: 404, 400, 400 respectively).

**Do:**
1. Create `ResourceNotFoundException` — a simple `public class ResourceNotFoundException extends RuntimeException { public ResourceNotFoundException(String message) { super(message); } }`.
2. Create `GlobalExceptionHandler.java`:
   ```java
   @RestControllerAdvice
   public class GlobalExceptionHandler {
       @ExceptionHandler(ResourceNotFoundException.class)
       public ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
           ProblemDetail pd = ProblemDetail.create(ex.getMessage());
           pd.setStatus(HttpStatus.NOT_FOUND.value());
           return ResponseEntity.status(HttpStatus.NOT_FOUND).body(pd);
       }
       @ExceptionHandler(IllegalArgumentException.class)
       public ResponseEntity<ProblemDetail> handleBadRequest(IllegalArgumentException ex) {
           ProblemDetail pd = ProblemDetail.create(ex.getMessage());
           pd.setStatus(HttpStatus.BAD_REQUEST.value());
           return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
       }
       @ExceptionHandler(MethodArgumentNotValidException.class)
       public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
           // Reuse the logic from ValidationExceptionHandler, or delegate to it.
           // For simplicity, create a ProblemDetail with title "Validation failed" and status 400.
           ProblemDetail pd = ProblemDetail.build(ex.getMessage());
           pd.setStatus(HttpStatus.BAD_REQUEST.value());
           return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
       }
   }
   ```
3. Run `.\mvnw.cmd clean test` → green.
4. Run `.\mvnw.cmd spring-boot:run` and test with `curl http://localhost:8080/api/v1/health/nonexistent` → if you wired a handler that throws `ResourceNotFoundException` for a missing ID, you'd get 404. Since you don't have a resource-getting endpoint yet, just confirm the app starts and the handler class is on the classpath.
5. Commit: `feat: GlobalExceptionHandler with ResourceNotFound + IllegalArgument + validation mapping`

**Check:** App starts; handler class loads; `clean test` green.

**Learn / interview note:** 
- `"Exception handling is not the same as error handling."` — exceptions are *abnormal* control flow; use them for truly unexpected cases (DB deadlocks, programming errors). Business rule violations (user tries to borrow retired equipment, validation failures) should be *expected* and handled with return codes / DTO validation, not exceptions. Your `GlobalExceptionHandler` catches the unexpected ones; the DTO validation handler catches the expected ones.
- `@RestControllerAdvice` vs `@ControllerAdvice`: the former adds `@ResponseBody` automatically (it's the REST equivalent). Place it in a package that covers all your controllers (same package or subpackage of your controller package).
- Status code mapping: `400 Bad Request` = client sent bad data; `404 Not Found` = resource doesn't exist; `409 Conflict` = state conflict (you'll use this in Phase 5/6 for overlapping bookings); `415 Unsupported Media Type` = wrong Content-Type header (you'll see this if you POST without `Content-Type: application/json`).
- **"Never swallow exceptions"** — your handlers always return a body; they never return `null` or `void`. A handler that returns `void` or `null` would result in a 500 or empty body, which is the opposite of the goal.

**Commit:** `feat: GlobalExceptionHandler complete (Phase 2.4)`

---

## Sub-phase 2.5 — Pagination and sorting on collection endpoints (30 min)

**Goal:** Introduce `Page`/`Slice` on a list endpoint, even if the data is in-memory for now. This establishes the contract for Phase 3 when it becomes database-backed.

**Design (create these):**
- A simple `@GetMapping` that returns a `Page<EquipmentSummaryDTO>` even if the stream is hard-coded.
- Query parameters: `page=0&size=20&sort=name,asc`.

**Do:**
1. In your controller package, add a new controller (or extend an existing one) with a method:
   ```java
   @GetMapping("/api/v1/labs")
   public Page<EquipmentSummaryDTO> listLabs(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size,
                                             @RequestParam(defaultValue = "name") String sort) {
       // Hard-coded list of DTOs for now — you'll replace with a repository call in Phase 3.
       // For now, return Page.empty() or Page.of(singletonList(...)) — the signature matters.
       // Actually, to keep it simple and compilation-friendly, return Page.empty().
       return Page.empty();
   }
   ```
   (You'll need `import org.springframework.data.domain.Page;` and `import org.springframework.data.domain.Pageable;` or use the three-param form as shown.)
2. Run `.\mvnw.cmd spring-boot:run` and test:
   `curl "http://localhost:8080/api/v1/labs?page=0&size=2&sort=name,asc"` → `200 OK` with an empty `Page` JSON (has `size`, `totalElements` = 0, `content` = []). This proves the pagination contract works even before there's data.
3. Commit: `feat: Pagination on /api/v1/labs (Spring Data Page)`

**Check:** `curl` returns a JSON body with `{"size":2,"totalElements":0,"content":[],"number":0,"sort":["name"],"first":true,"last":true,"numberOfElements":0,"empty":true}` — the `Page` shape is present and valid.

**Learn / interview note:** 
- `Page` vs `Slice`: `Page` knows `totalElements` (requires a count query); `Slice` only knows `hasNext()` (cheaper, doesn't count total). For an API that will have many records, `Page` is the convention, but `Slice` is fine when you only need "more pages exist?" not "how many total?". Your code will use `Page` per the book's §3.12.
- Spring Data automatically translates `?page=0&size=20&sort=name,asc` into a `Pageable` object via method‑parameter resolution. You don't manually parse these — you just add the parameters (or a single `Pageable` param) and Spring does the conversion.
- **Avoid returning unbounded collections** — the book (§6.2) explicitly warns about this. Even a `List<EquipmentSummaryDTO>` without pagination would work at test time but is an anti-pattern for production. `Page` forces the client to ask for a page size, and the server to impose a limit.
- For sorting, `?sort=name` maps to `Sort.by("name")`; `?sort=name,asc` maps to `Sort.by(Sort.Direction.ASC, "name")`. Multiple `?sort` parameters are also supported.

---

## Sub-phase 2.6 — API contract: versioning, idempotency, and HTTP method semantics (30 min)

**Goal:** Document and enforce the `/api/v1` base path, distinguish `PUT` vs `PATCH`, and choose status codes deliberately.

**Do (deliberate discussion + code hygiene, not necessarily new files):**
1. **Versioning check:** Confirm every controller is under `/api/v1` (your `@RequestMapping` base). If any stray endpoint exists outside that path, move it. This is the "no accidental API versioning" rule from §6.2.
2. **PUT vs PATCH decision (write this in `PROJECT-STATUS.md`):**
   - **PUT** = replace the entire resource. The client sends a complete representation; the server overwrites whatever was there. Idempotent — repeating the same PUT N times has the same effect as once. Use when the client can construct the full state.
   - **PATCH** = partial update. The client sends *only* the fields to change; the server merges them with the existing state. Not necessarily idempotent (two PATCHes with different partial data may produce different results). Use when the client sends a delta.
   - For LabVault: `POST /api/v1/labs` creates a lab (201). `PUT /api/v1/labs/{id}` would replace all lab fields; `PATCH /api/v1/labs/{id}` would update only the fields provided. Record this decision now so you don't retrofit later.
3. **Status code checklist** (verify your controllers map correctly):
   - `POST /api/v1/labs` → `201 Created` (with `Location` header pointing at the new resource).
   - `GET /api/v1/labs/{id}` → `200 OK` if found, `404 Not Found` if not.
   - `POST /api/v1/labs` with invalid DTO → `400 Bad Request` (validation).
   - `PATCH /api/v1/labs/{id}` with valid data → `200 OK` or `204 No Content` (if you choose not to return the updated resource).
   - `DELETE /api/v1/labs/{id}` → `204 No Content` (if successful).
   - Any business-rule violation → `409 Conflict` (e.g., booking overlap in Phase 5/6).
4. Run `.\mvnw.cmd clean test` → green (nothing broke).
5. Commit: `feat: API contract documented (PUT/PATCH/v1/status-code map)`

**Check:** `git diff` shows you added a decision table or notes in `PROJECT-STATUS.md`; no compilation errors.

**Learn / interview note:** 
- *"HTTP method semantics are part of the contract, not just convention."` — GET is safe/idempotent, POST is not, PUT is idempotent, PATCH may not be. Your API should choose the method that matches the semantics, and the HTTP status code should match the operation. Clients (including automated tests) depend on these codes."
- **"201 Created" requires a `Location` header** pointing to the new resource's URI — Spring MVC can add it automatically if you `ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri()` in the create method, but for Phase 2 you're just documenting the intent. In Phase 5 you'll implement it.
- The `/api/v1` base path is a *contract* for the life of this project. If you ever need `/api/v2`, you version the whole application, not individual endpoints piecemeal.

---

## Sub-phase 2.7 — Consolidation, one working controller, and documentation (30 min)

**Goal:** End Phase 2 with a clean structure, one controller that actually returns data, and your interview notes.

**Do:**
1. **Final structure audit.** Expected end state (adjust if you added/removed files, but every file must earn its place):
   ```
   src/main/java/com/labvault/api/controller/
   ├── HealthController.java
   └── (any other controllers you created, e.g. a placeholder LabsController with pagination)
   src/main/java/com/labvault/api/dto/
   ├── HealthResponseDTO.java
   ├── LabCreateRequest.java
   └── EquipmentSummaryDTO.java
   src/main/java/com/labvault/api/validation/
   ├── Violation.java
   └── ValidationExceptionHandler.java
   src/main/java/com/labvault/api/exception/
   ├── ResourceNotFoundException.java
   └── GlobalExceptionHandler.java
   src/main/resources/application.properties   (unchanged from Phase 1, just `spring.application.name`)
   ```
   Delete any scratch files from earlier sub-phases (`deps.txt`, `startup-debug.log`, etc.) or ensure they're gitignored. They are not source.
2. **One fully working controller.** Ensure `HealthController` (with its DTO) compiles, starts, and returns valid JSON via `curl`. If you also have a `LabsController` with pagination returning `Page.empty()`, verify it also starts and returns 200 with a valid `Page` shape. If any controller fails to compile, delete it or fix it — don't leave broken code.
3. **Full verification:** `.\mvnw.cmd clean test` → green; `.\mvnw.cmd spring-boot:run` → app starts, `Ctrl+C` stops it; `curl http://localhost:8080/api/v1/health` → JSON; `curl "http://localhost:8080/api/v1/labs?page=0&size=2"` → `Page` JSON; `git status` clean (or with only intended Phase 2 changes).
4. **Documentation:** update `PROJECT-STATUS.md` (create/update): current sub-phase complete, decisions made (web starter added, DTOs as records, validation approach, PUT/PATCH choice, pagination contract, status-code map), tests run + results, known issues (none expected), next task = Phase 3 detailed plan (persistence). Add a short *Interview notes — Chapter 2* section answering, **in your own words**: REST controller vs `@RestController`, request/response DTOs vs entities, Jakarta Bean Validation mechanics, `@RestControllerAdvice` / ProblemDetail, pagination (`Page` vs `Slice`), PUT vs PATCH semantics and when to choose each, and the `/api/v1` contract.
5. **Tag the milestone:** `git tag phase-2-complete` after the final commit (optional but makes Phase 3 a clean starting line).

**Commit:** `feat: Phase 2 complete — REST API foundation (controllers + DTOs + validation + exception handling)` (+ tag).

---

## Phase 2 exit checklist (all must be true)

- [ ] `spring-boot-starter-web` added to `pom.xml`; app stays running via embedded Tomcat; `Ctrl+C` stops it.
- [ ] `HealthController` (with `HealthResponseDTO`) returns valid JSON at `GET /api/v1/health`.
- [ ] `LabCreateRequest` is a record with Jakarta constraint annotations (`@NotBlank`, `@Size`).
- [ ] `ValidationExceptionHandler` (`@RestControllerAdvice`) compiles and the app starts.
- [ ] `GlobalExceptionHandler` maps `ResourceNotFoundException` → 404, `IllegalArgumentException` → 400, `MethodArgumentNotValidException` → 400 — all returning `ProblemDetail` JSON.
- [ ] `LabsController` (or equivalent) has a `GET` method returning `Page<EquipmentSummaryDTO>` (even if empty) and accepts `?page=0&size=20&sort=name,asc`.
- [ ] `PUT` vs `PATCH` decision recorded in `PROJECT-STATUS.md` with the rule for when to choose each.
- [ ] Status-code mapping documented: POST→201, GET→200/404, validation failure→400, not found→404, conflict→409, delete→204.
- [ ] Dependency tree still shows `jakarta.validation` present; fat-jar `BOOT-INF/lib` has the expected libs; JUnit jars still absent (test scope).
- [ ] `PROJECT-STATUS.md` updated with Phase 2 decisions; Chapter 2 interview notes written in your own words.
- [ ] You can explain aloud, without notes: REST controller role, DTO purpose vs entity, validation at the API boundary, ProblemDetail/RFC 7807, pagination contract, PUT idempotency vs PATCH delta, and the `/api/v1` base-path convention.

**Bring back when done:** (1) final package tree listing the controller/DTO/exception/validation files that survive, (2) `clean test` result line with test count, (3) your one-sentence explanation of why `PUT` is idempotent but `PATCH` may not be (and which LabVault use-case maps to which), (4) the three status-code mappings you wrote in `PROJECT-STATUS.md` (POST/GET/validation failure), (5) any deviation + reason, (6) any error text verbatim you got stuck on. Next: detailed plan for **Phase 3 — PostgreSQL persistence (book Chapter 3)**, where the four core entities and their relationships get mapped to the database.

---

## Troubleshooting (Phase 2 common failures, in order of likelihood)

| Symptom | Likely cause | Fix / investigate |
|---|---|---|
| `curl` returns HTML (Whitelabel error) instead of JSON | No handler mapped to the path, or handler missing `@RestController`, or `@RequestMapping` path mismatch | Confirm the class has `@RestController`; confirm the method has `@GetMapping` or `@RequestMapping` with the exact path; check for trailing slashes; `mvnw compile` first to ensure no squiggles. |
| `404 Not Found` from `/api/v1/health` | Port mismatch (app running on different port), or `server.port` conflict with another service, or the handler path is wrong | Run `.\mvnw.cmd spring-boot:run` and check the console for the actual port; `curl http://localhost:8080` first to see if the app is up; verify `@RequestMapping("/api/v1/health")` matches what you typed. |
| `MethodArgumentNotValidException` not thrown (validation silent) | `@Validated` not on the method parameter, or `spring.mvc.contentnegotiation.favor-parameter=false` interfering, or you didn't actually send `Content-Type: application/json` | Add `@Validated` to the method signature; ensure the `curl` command includes `-H "Content-Type: application/json"`; confirm the DTO has constraint annotations. |
| `ProblemDetail` not returned (stack trace instead) | `GlobalExceptionHandler` not on classpath, or handler method signature wrong (return type not `ResponseEntity<ProblemDetail>` or `ProblemDetail`), or `ProblemDetail.build()` vs `ProblemDetail.create()` mismatch | Check the handler method's return type and the `ProblemDetail` factory you used; add a `System.out.println` temporarily if needed to see what's happening; ensure `spring-web` brings `ProblemDetail` (it does via `spring-boot-starter-web`). |
| `Page.empty()` compiles but `curl` returns `{"size":0,"totalElements":0,...}` with unexpected fields | `Page` default serialization includes `number`, `sort`, `dir`, `offset` etc. — this is normal; the shape is correct even when empty. If you only want `content`, you'd use a custom serializer, but for Phase 2 the full `Page` JSON is the expected learning outcome. |
| `Jakarta.validation` not on `dependency:tree` | You removed `spring-boot-starter-web` or it wasn't added in 2.0, or you have a custom `pom.xml` that overrides dependency management | Re-add `<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>` in `pom.xml`; run `.\mvnw.cmd dependency:tree` to confirm. |
| VS Code Java squiggles on `record` or `Instant` but Maven builds green | Java language server index stale after adding new dependencies or records | `Java: Clean Java Language Workspace` (Command Palette); or `mvnw compile` from terminal is the authoritative result — trust it over squiggles during active development. |
| Test `contextLoads` fails after adding web starter | Usually means something else broke the context (circular bean, missing component). Run `.\mvnw.cmd clean test -X` and look at the first `Caused by:` line — it will point to the real cause. Common: a `@Service` with a circular constructor dependency you introduced in Phase 1. |
