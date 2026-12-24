# Phase 4 — Security & authorization (book Chapter 4)

**Parent plan:** `ide-docs/PHASE-PLAN.md`
**Source of truth:** `ide-docs/PROJECT-REQUIREMENTS.md` (§4.3, §5, §6.4, §11)
**Status:** Planning only — no security code written yet

## Goal

Server-side authentication and authorization: database-backed users, roles (`USER`, `ADMIN`), ownership checks, no privilege escalation, covered by security tests.

**Authentication mechanism for this phase:** session-based first (no JWT, no OAuth). JWT/OAuth are deferred extensions — introduced only after understanding token/expiry/revocation trade-offs. This is a deliberate choice, not an omission.

---

## Sub-phase structure

Phase 4 is broken into six sub-phases, each producing a working, demonstrable increment before the next begins:

| Sub-phase | Focus |
|-----------|-------|
| 4.1 | Spring Security filter chain + security configuration |
| 4.2 | Database-backed `UserDetailsService` + bcrypt password encoder |
| 4.3 | Authorization rules (HTTP + method security) |
| 4.4 | Ownership enforcement on bookings (IDOR/BOLA prevention) + privilege-escalation guards |
| 4.5 | Logout / session behavior |
| 4.6 | Security tests + interview readiness |

Do not move to the next sub-phase merely because code compiles; each sub-phase needs a working demonstration and the user's explanation of the concepts learned.

---

## Sub-phase 4.1 — Spring Security filter chain + security configuration

**Goal:** Add Spring Security to the application, inspect its default behavior, and establish a `/api/v1`-aware `SecurityFilterChain` that authenticates before requests reach controllers.

**Concepts to cover:** `spring-boot-starter-security`, `SecurityFilterChain`, `HttpSecurity`, the filter chain, `Authentication` and `SecurityContext`, how Spring Security intercepts requests before controllers, `401 Unauthorized` vs `403 Forbidden`.

**Tasks:**

1. Add `spring-boot-starter-security` to `pom.xml` (only this dependency — no JWT/OAuth yet).
2. Observe default Spring Security behavior: auto-generated password at startup, protected endpoints, login form behavior (session-based defaults). Document what the default filter chain protects and what it does not.
3. Create `security.SecurityConfig` with a `SecurityFilterChain` bean:
   - Permit public endpoints: `POST /api/v1/users` (registration), health/actuator if present.
   - Require authentication for all other `/api/v1/**` endpoints.
   - Configure `/api/v1` base path awareness.
   - CSRF: decide deliberately for the API+session arrangement (session-based API → CSRF applies to state-changing requests from browser clients; document the decision, do not disable by habit).
4. Configure exception translation: `AccessDeniedHandler` → `403`, `AuthenticationEntryPoint` → `401`, returning consistent `ProblemDetail` payloads matching `GlobalExceptionHandler` style.
5. Wire `security` package under `com.labvault.lab_equipment_management_api`.
6. Verify: application starts, unauthenticated calls to protected endpoints return `401`, registration stays public.

**Files to create:**
- `src/main/java/com/labvault/lab_equipment_management_api/security/SecurityConfig.java`
- `src/main/java/com/labvault/lab_equipment_management_api/security/JwtAuthenticationEntryPoint.java` → actually session-based, name it `ApiAuthenticationEntryPoint.java` (returns `401 ProblemDetail`)
- `src/main/java/com/labvault/lab_equipment_management_api/security/ApiAccessDeniedHandler.java` (returns `403 ProblemDetail`)

**Files to modify:** `pom.xml` (add security starter)

**Verification:** Start app; `curl` a protected endpoint without credentials → `401`; `curl` registration → `200`/`201` unaffected.

---

## Sub-phase 4.2 — Database-backed `UserDetailsService` + bcrypt password encoder

**Goal:** Replace any temporary dev-only user resolution with database-backed user lookup through Spring Security's `UserDetailsService`, and store passwords using bcrypt (adaptive, one-way hash — never plaintext or reversible encryption).

**Concepts to cover:** `UserDetails`, `UserDetailsService`, `PasswordEncoder`, `BCryptPasswordEncoder`, hashing vs encryption, `DaoAuthenticationProvider`, `AuthenticationProvider`, `SecurityContext`, salt handling (bcrypt manages internally), why adaptive encoders matter.

**Tasks:**

1. Confirm `User` entity exists with: `id`, `fullName`, `email` (unique), `passwordHash`, `role` (`USER`/`ADMIN`), `createdAt`, `updatedAt`. Add missing fields/constraints if needed (migration via Flyway/Liquibase or `ddl-auto` local stage per Phase 3 conventions).
2. Create `security.domain.UserPrincipal` implementing `UserDetails`, wrapping `User` — grants authorities derived from `role` (`ROLE_USER`, `ROLE_ADMIN`), never exposes `passwordHash` in `getPassword()` beyond what Spring Security needs.
3. Create `repository.UserRepository` method `findByEmail(String email)` (derived finder) if not present.
4. Create `service.UserDetailsServiceImpl` implementing `UserDetailsService`:
   - `loadUserByUsername(email)` → looks up user by email, throws `UsernameNotFoundException` (generic message — no account enumeration).
   - Maps `User` → `UserPrincipal`.
5. Create `security.PasswordEncoderConfig` (or a `@Configuration` method) exposing `BCryptPasswordEncoder` as a bean.
6. Create `service.AuthService` (or registration service) that:
   - Normalizes email (lowercase/trim).
   - Rejects registration if email already exists (generic error, no enumeration).
   - Hashes password with `passwordEncoder.encode()` before saving.
   - **Never** lets the client-supplied request set `role` — registration always assigns `USER`.
7. Wire `DaoAuthenticationProvider` (via `SecurityConfig`) using the `UserDetailsService` + `PasswordEncoder`.
8. Update `POST /api/v1/users` registration controller to use `AuthService`; remove any temporary dev-only user resolution.
9. Verify: register a user with bcrypt hash stored; authenticate via session-based login; wrong password rejected generically; nonexistent email rejected without revealing whether the account exists.

**Files to create:**
- `src/main/java/com/labvault/lab_equipment_management_api/security/domain/UserPrincipal.java`
- `src/main/java/com/labvault/lab_equipment_management_api/security/service/UserDetailsServiceImpl.java`
- `src/main/java/com/labvault/lab_equipment_management_api/security/config/PasswordEncoderConfig.java` (or bean in SecurityConfig)
- `src/main/java/com/labvault/lab_equipment_management_api/security/service/AuthService.java`
- `src/main/java/com/labvault/lab_equipment_management_api/dto/request/RegisterRequest.java` (if not existing)
- `src/main/java/com/labvault/lab_equipment_management_api/dto/request/LoginRequest.java`

**Files to modify:**
- `src/main/java/com/labvault/lab_equipment_management_api/domain/User.java` (add `passwordHash`, `role` if missing)
- `src/main/java/com/labvault/lab_equipment_management_api/repository/UserRepository.java` (add `findByEmail`)
- `SecurityConfig.java` (wire `DaoAuthenticationProvider`)
- Registration controller (use `AuthService`, protect role assignment)

**Verification:** Register → password hash in DB is not plaintext; login with correct credentials → authenticated session; login with wrong password → `401` generic message; registration with existing email → generic error, no enumeration.

---

## Sub-phase 4.3 — Authorization rules (HTTP + method security)

**Goal:** Configure authorization for public, authenticated, and admin-only endpoints; enable method-level security where it clarifies business authorization.

**Concepts to cover:** `HttpSecurity.authorizeHttpRequests`, role-based vs resource-based authorization, `@PreAuthorize`/`@PostAuthorize`, `hasRole`/`hasAuthority`, `ROLE_` prefix convention, method security (`@EnableMethodSecurity`), `403 Forbidden` for authenticated-but-not-authorized.

**Tasks:**

1. Enable method security: `@EnableMethodSecurity` on a configuration class.
2. In `SecurityConfig`, define `authorizeHttpRequests`:
   - `POST /api/v1/users` → `permitAll()` (public registration)
   - `GET /api/v1/labs`, `GET /api/v1/labs/{id}`, `GET /api/v1/equipment`, `GET /api/v1/equipment/{id}`, `GET /api/v1/equipment/search` → `authenticated()` (decide deliberately per §5; default authenticated for now)
   - `POST /api/v1/labs`, `PUT/PATCH /api/v1/labs/{id}`, `DELETE /api/v1/labs/{id}` → `hasRole("ADMIN")`
   - `POST /api/v1/equipment`, `PUT/PATCH /api/v1/equipment/{id}`, `DELETE /api/v1/equipment/{id}` → `hasRole("ADMIN")`
   - `POST /api/v1/bookings` → `authenticated()` (authenticated user can book for themselves)
   - `GET /api/v1/bookings/me` → `authenticated()`
   - `PATCH /api/v1/bookings/{id}/cancel` → `authenticated()` (ownership checked at service layer in 4.4)
   - `PATCH /api/v1/bookings/{id}/approve`, `PATCH /api/v1/bookings/{id}/reject` → `hasRole("ADMIN")`
   - All other `/api/v1/**` → `denyAll()` or `authenticated()`
3. Add `@PreAuthorize` on service methods where business authorization is clearer than URL patterns:
   - `BookingService.approve/reject` → `hasRole("ADMIN")` AND ownership check (not own booking)
   - `LabService`/`EquipmentService` mutating methods → `hasRole("ADMIN")`
4. Ensure `User` role maps to `ROLE_USER` / `ROLE_ADMIN` authorities (Spring Security `ROLE_` prefix convention).
5. Verify: normal user calling admin endpoint → `403`; unauthenticated call → `401`; admin calling admin endpoint → `200`.

**Files to create/modify:**
- `SecurityConfig.java` (add `authorizeHttpRequests`, `@EnableMethodSecurity`)
- Service methods: add `@PreAuthorize` where appropriate (`BookingService`, `LabService`, `EquipmentService`)

**Verification:** Matrix of role × endpoint × expected status (see §4.6 test plan).

---

## Sub-phase 4.4 — Ownership enforcement + privilege-escalation guards

**Goal:** Enforce object-level authorization so a user accesses/cancels only their own bookings (IDOR/BOLA prevention), and no user can elevate themselves to `ADMIN`.

**Concepts to cover:** IDOR/BOLA, object-level authorization, `SecurityContextHolder.getContext().getAuthentication()`, `Authentication.getPrincipal()`, deriving current user from security context (never client-supplied `userId`), role immutability on registration/profile updates.

**Tasks:**

1. Create `security.SecurityUtils` (or similar) helper:
   - `getCurrentUserId()` / `getCurrentUser()` — extracts authenticated `User` (or `UserPrincipal`) from `SecurityContext`.
   - Throws `AuthenticationException`-style or returns `Optional` when no authentication present.
2. Update `BookingService`:
   - `getById(Long id)`: load booking, compare `booking.getUser().getId()` to current user ID unless current user is `ADMIN`; throw `AccessDeniedException` otherwise.
   - `cancel(Long id)`: same ownership check; only `PENDING` bookings cancellable (business rule, enforced in service).
   - `create(...)`: derive user from security context — **remove** `request.userId()` from `CreateBookingRequest`; the controller/service must never trust a client-supplied `userId`.
3. Update `User` profile/update flows: ignore or reject client-supplied `role` changes; role can only be set by admin through a dedicated admin path (out of scope for now — document as deferred).
4. Update `BookingService.approve/reject`: admin cannot approve/reject their own booking (rule §3.1 #2): if `booking.getUser().getId() == currentUserId` → `403`/business error.
5. Ensure no endpoint accepts client-supplied `userId` for listing bookings (`GET /api/v1/bookings/me` derives current user from context).
6. Verify IDOR: user A creates booking; user B (authenticated) calls `GET /api/v1/bookings/{id}` or `PATCH /api/v1/bookings/{id}/cancel` → `403`.

**Files to create:**
- `src/main/java/com/labvault/lab_equipment_management_api/security/SecurityUtils.java` (current-user extraction)

**Files to modify:**
- `BookingService.java` (ownership checks, remove client-supplied userId, admin self-approval guard)
- `CreateBookingRequest.java` (remove `userId` field if present)
- `BookingController.java` (derive current user from context)
- Any profile/update controller (reject role changes)

**Verification:** IDOR test (user B accesses user A's booking → `403`); self-approval guard (admin tries to approve own booking → error); registration cannot assign `ADMIN`.

---

## Sub-phase 4.5 — Logout / session behavior

**Goal:** Implement logout and session invalidation per the session-based authentication mechanism chosen in 4.1/4.2.

**Concepts to cover:** `HttpSession`, `SecurityContextLogoutHandler`, session invalidation, logout endpoint, session fixation (briefly), why logout matters for stateful auth.

**Tasks:**

1. Configure logout in `SecurityConfig`: `logout()` with logout URL (e.g., `POST /api/v1/logout`), invalidating session and clearing `SecurityContext`.
2. Add a `LogoutController` or rely on Spring Security's built-in logout; return `204 No Content` on successful logout.
3. Verify: authenticated user calls logout → session invalidated; subsequent calls to protected endpoints → `401`.

**Files to create/modify:**
- `SecurityConfig.java` (logout configuration)
- Optional: `src/main/java/com/labvault/lab_equipment_management_api/security/controller/LogoutController.java`

**Verification:** Logout then access protected endpoint → `401`.

---

## Sub-phase 4.6 — Security tests + interview readiness

**Goal:** Write security tests covering allowed and denied operations; produce interview-notes; verify against Chapter 4 definition of done.

**Concepts to cover:** `@WithMockUser`, `@WithUserDetails`, `MockMvc` with Spring Security, testing `401` vs `403`, IDOR test cases, negative security tests.

**Tasks:**

1. Add `spring-boot-starter-test` (security test support) if not present.
2. Write `SecurityIntegrationTest` (or per-controller test classes) using `MockMvc`:
   - **Authentication:**
     - Unauthenticated access to protected endpoint → `401`.
     - Login with valid credentials → authenticated (`200` on `GET /api/v1/bookings/me`).
     - Login with invalid credentials → `401` (generic, no enumeration).
   - **Authorization (role-based):**
     - `USER` accessing admin endpoints (`POST /api/v1/labs`, `POST /api/v1/equipment`, `PATCH /api/v1/bookings/{id}/approve`) → `403`.
     - `ADMIN` accessing admin endpoints → `200`/`201`.
   - **Ownership (IDOR/BOLA):**
     - User A creates booking; User B fetches/cancels it → `403`.
     - User A fetches/cancels own booking → `200`.
   - **Privilege escalation:**
     - Registration with `role=ADMIN` → stored as `USER` (or rejected).
     - Admin cannot approve own booking.
   - **Logout:**
     - After logout → `401`.
3. Run `mvnw test`; confirm all security tests pass.
4. Create/update interview-notes document for Chapter 4 (concepts learned, decisions, Q&A, bugs, limitations).
5. Update `PROJECT-STATUS.md` per §10.7.

**Files to create:**
- `src/test/java/com/labvault/lab_equipment_management_api/security/SecurityIntegrationTest.java` (or split by concern)

**Verification:** `mvnw test` passes; all denied-operation assertions return correct `401`/`403`.

---

## Definition of done (Chapter 4)

From `PROJECT-REQUIREMENTS.md` §11:

- [ ] Authentication uses database-backed users.
- [ ] Passwords are stored using a suitable password hashing/encoding strategy (bcrypt).
- [ ] Role-based authorization is implemented (`USER`, `ADMIN`).
- [ ] Booking ownership is enforced server-side.
- [ ] Users cannot elevate their own privileges.
- [ ] Admin-only operations are protected.
- [ ] Security tests prove both allowed and denied access behavior.
- [ ] The user can explain authentication, authorization, CSRF, the filter chain, and IDOR/BOLA prevention.

**Hard outs-of-scope for this phase (do not add):** JWT, OAuth/Google login, Redis, frontend. These are Chapter 9+ extensions per §9.

---

## Suggested execution order

1. **4.1** Security filter chain (baseline protection)
2. **4.2** Database-backed users + bcrypt (real authentication)
3. **4.3** Authorization rules (who may call what)
4. **4.4** Ownership + escalation guards (object-level authorization)
5. **4.5** Logout / session
6. **4.6** Tests + interview readiness

After 4.6 completes and the user can explain the concepts, Phase 4 is done and work moves to Phase 5 (Booking business workflow).
