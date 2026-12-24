# Phase 4 — Security, authentication & authorization

**Parent plan:** `ide-docs/PHASE-PLAN.md`  
**Source of truth:** `ide-docs/PROJECT-REQUIREMENTS.md` (§4.3, §5, §6.4, §9, §11)  
**Status:** Planning only — confirm the project requirements before implementation.

## Goal

Implement production-minded API security for the Lab Equipment Management API:

- Database-backed user accounts and secure password storage.
- `USER` and `ADMIN` roles, with server-side authorization.
- Booking ownership checks and protection against IDOR/BOLA.
- JWT-based authentication for API requests.
- OAuth 2.0 / OpenID Connect login through an external identity provider (Google is the initial candidate).
- Secure token lifecycle, logout/revocation strategy, and security tests.

**Architecture decision:** Use JWT bearer access tokens to authenticate API calls. Use OAuth 2.0 / OpenID Connect only as an external login mechanism. After a successful external login, the backend links or creates the local account and issues its own application tokens. Do not treat an OAuth access token issued by Google as this API's access token.

This plan is backend-focused. Frontend login screens and client-side token handling are outside this phase unless the parent project plan explicitly brings them into scope.

---

## Important design decisions

1. **JWT is not encryption.** A signed JWT protects integrity, not confidentiality. Do not put passwords, secrets, or sensitive personal data in its payload.
2. **Use short-lived access tokens.** Start with a configurable lifetime such as 10–15 minutes; make the value configurable rather than hardcoding it throughout the codebase.
3. **Use refresh-token rotation.** Refresh tokens should be high-entropy opaque values, stored hashed in the database, rotated on use, and revocable. Do not make refresh tokens long-lived JWTs without a clear reason.
4. **Choose one token transport strategy and document it.** For a pure API, accept access tokens in `Authorization: Bearer ...`. If refresh tokens are delivered in cookies, use `HttpOnly`, `Secure`, and an appropriate `SameSite` policy, and protect cookie-authenticated state-changing endpoints against CSRF.
5. **Do not store access or refresh tokens in application logs.** Redact `Authorization`, cookies, passwords, OAuth codes, and token responses from logs.
6. **OAuth means OpenID Connect login here.** Use the provider's supported Authorization Code flow; use PKCE where applicable. Validate state and nonce, exact redirect URIs, issuer, audience, signature, and token expiry. Never accept an arbitrary provider-supplied email as proof of identity without validating the provider identity claims.
7. **Local authorization remains authoritative.** External provider claims do not assign `ADMIN`. Map a verified external identity to a local user, and load roles from the local database.
8. **No client-supplied user identity for protected actions.** Derive the current user from the authenticated principal, not a `userId` request parameter or body field.
9. **Use database migrations** (Flyway/Liquibase, according to the project's existing convention) for security-related schema changes. Avoid relying on `ddl-auto=update` for production schema evolution.
10. **JWT does not eliminate concurrency or object-authorization concerns.** Keep ownership checks and business validation in the service layer.

---

## Sub-phase structure

| Sub-phase | Focus |
|---|---|
| 4.1 | Security foundation, filter chain, API error responses |
| 4.2 | Local accounts, `UserDetailsService`, password hashing |
| 4.3 | JWT access-token authentication |
| 4.4 | Authorization rules, roles, ownership, privilege-escalation protection |
| 4.5 | Refresh tokens, rotation, revocation, logout |
| 4.6 | OAuth 2.0 / OpenID Connect login |
| 4.7 | Security integration tests, threat checks, documentation, interview readiness |

Do not move forward merely because the application compiles. Each sub-phase needs a working demonstration, tests, and an explanation of the concepts.

---

## Sub-phase 4.1 — Security foundation and API filter chain

**Goal:** Add Spring Security and establish a predictable API security boundary.

**Concepts:** `spring-boot-starter-security`, `SecurityFilterChain`, `HttpSecurity`, filter ordering, `Authentication`, `SecurityContext`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, `401` vs `403`.

**Tasks:**

1. Add `spring-boot-starter-security`.
2. Observe Spring Security's defaults and document the default login behavior and generated development password. Do not keep the generated-password setup as the application's authentication design.
3. Create `security.SecurityConfig` with a `SecurityFilterChain`.
4. Define the initial route policy:
   - `POST /api/v1/users` (registration): public.
   - OAuth login initiation and callback routes: public to the application security layer but validated by the OAuth protocol flow.
   - Health endpoint: public only if required; expose no sensitive actuator details.
   - Other `/api/v1/**` routes: authenticated by default.
   - Unknown routes: deny by default where practical.
5. Configure stateless API behavior for bearer-token authentication in the JWT sub-phase. Do not mix form login/session authentication into the API chain accidentally.
6. Decide CSRF behavior based on token transport:
   - Bearer tokens supplied explicitly in the `Authorization` header are not automatically sent by browsers cross-site, so a stateless bearer-only API commonly disables CSRF for that API chain.
   - If authentication or refresh credentials are carried in cookies, CSRF protection is required for relevant state-changing requests.
   - Record the final decision and its rationale; do not disable CSRF without checking the transport design.
7. Add API-specific `AuthenticationEntryPoint` and `AccessDeniedHandler` returning consistent `ProblemDetail` responses:
   - Missing/invalid authentication → `401`.
   - Authenticated but insufficient authority → `403`.
8. Ensure CORS is configured only for known client origins if browser clients are introduced. Do not use wildcard origins together with credentials.
9. Verify registration remains public and protected routes reject anonymous requests.

**Files (suggested):**

- `security/SecurityConfig.java`
- `security/ApiAuthenticationEntryPoint.java`
- `security/ApiAccessDeniedHandler.java`

**Verification:**

- Application starts.
- Anonymous request to a protected endpoint returns `401` with the standard API error shape.
- Registration remains reachable.
- Unknown or disallowed routes do not become accidentally public.

---

## Sub-phase 4.2 — Database-backed local accounts and password hashing

**Goal:** Authenticate users against the application's database and store passwords safely.

**Concepts:** `UserDetails`, `UserDetailsService`, `PasswordEncoder`, bcrypt, adaptive password hashing, `DaoAuthenticationProvider`, account enumeration, email normalization.

**Tasks:**

1. Confirm the `User` entity and database schema support:
   - `id`
   - `fullName`
   - normalized, unique `email`
   - `passwordHash` (nullable only if the account is OAuth-only)
   - `role` (`USER` or `ADMIN`)
   - account state such as `enabled` / `locked` if required
   - `createdAt`, `updatedAt`
2. Add a unique database constraint/index for normalized email. Application-level duplicate checks alone are not sufficient under concurrent registration.
3. Add a migration for missing columns, constraints, and indexes.
4. Create `UserPrincipal implements UserDetails`, wrapping the local `User`.
   - Map local roles to `ROLE_USER` / `ROLE_ADMIN`.
   - Return the stored password hash from `getPassword()` when using password authentication.
   - Never serialize the principal or password hash in API responses.
5. Add `UserRepository.findByEmail(...)` using the project's email-normalization convention.
6. Implement `UserDetailsService` to load by normalized email. Use a generic authentication failure externally so login does not reveal whether an account exists.
7. Expose a `PasswordEncoder` bean. Prefer Spring Security's `DelegatingPasswordEncoder` configuration (with bcrypt as the selected encoder) so stored hashes can be versioned and upgraded later. Never store plaintext or reversible-encrypted passwords.
8. Implement registration:
   - Normalize email (trim and lowercase using a consistent rule).
   - Validate password length and basic policy.
   - Hash the password before persistence.
   - Assign `USER` on the server; ignore or reject any client-supplied role.
   - Handle duplicate-email database constraint violations cleanly.
9. Configure the authentication provider to use the database-backed `UserDetailsService` and `PasswordEncoder`.
10. Decide whether account lockout/rate limiting is required now; at minimum, document brute-force protection as a deployment/security requirement.

**Files (suggested):**

- `security/domain/UserPrincipal.java`
- `security/service/UserDetailsServiceImpl.java`
- `security/config/PasswordEncoderConfig.java`
- `service/AuthService.java`
- `dto/request/RegisterRequest.java`
- `repository/UserRepository.java`

**Verification:**

- Registration stores a password hash, not the submitted password.
- Correct credentials authenticate.
- Wrong password and unknown email produce equivalent public error behavior.
- Duplicate email is rejected, including concurrent attempts.
- Registration cannot create an `ADMIN`.

---

## Sub-phase 4.3 — JWT access-token authentication

**Goal:** Issue and validate application JWT access tokens for protected API calls.

**Concepts:** JWT structure (header, payload, signature), claims, issuer, audience, expiry, signing keys, bearer authentication, stateless request processing, key rotation.

**Tasks:**

1. Choose a maintained JWT implementation compatible with the project's Spring Boot/Spring Security version. Prefer Spring Security OAuth2 Resource Server support for validating bearer JWTs rather than writing a custom JWT filter from scratch.
2. Configure signing and verification keys securely:
   - Use an asymmetric algorithm such as RSA or EC where appropriate.
   - Keep private signing keys outside source control and outside the repository.
   - Load secrets/keys through environment-specific secret management.
   - Never use a hardcoded development secret in committed configuration.
3. Define the access-token claims deliberately:
   - `iss` (issuer)
   - `sub` (stable local user identifier)
   - `aud` (this API)
   - `iat`, `exp`
   - `jti` if needed for tracing/revocation
   - roles/authorities only if the design accepts that role changes may not take effect until token expiry.
4. Do not include password hashes, secrets, or unnecessary personal information in JWT claims.
5. Implement a token service responsible for creating signed access tokens. Keep token creation separate from controllers.
6. Implement a login endpoint (for example, `POST /api/v1/auth/login`) that:
   - Authenticates credentials through Spring Security's authentication manager/provider.
   - Returns a short-lived access token.
   - Does not return password hashes or internal authentication details.
7. Configure the resource-server JWT support so requests with `Authorization: Bearer <token>` are authenticated.
8. Validate signature, allowed algorithm, issuer, audience, expiry, and not-before where used. Reject malformed, expired, unsigned, or incorrectly targeted tokens.
9. Map the local identity and authorities into the Spring Security `Authentication` / principal consistently.
10. Keep API error behavior consistent: absent/invalid/expired token → `401`; valid token without required role → `403`.
11. Document how role changes take effect. With roles embedded in access tokens, changes may take effect only after token expiry unless an additional server-side check/revocation mechanism is used.

**Files (suggested):**

- `security/jwt/JwtTokenService.java`
- JWT/resource-server configuration in `SecurityConfig.java`
- `controller/AuthController.java`
- `dto/request/LoginRequest.java`
- `dto/response/TokenResponse.java`

**Verification:**

- Valid login returns an access token.
- Valid token accesses protected endpoints.
- Missing, malformed, expired, wrong-signature, wrong-issuer, and wrong-audience tokens are rejected.
- Tampered token payload/signature is rejected.
- Role/authority mapping is tested.

---

## Sub-phase 4.4 — Authorization, ownership, and privilege-escalation protection

**Goal:** Enforce role-based and object-level authorization in the server, especially for bookings.

**Concepts:** `authorizeHttpRequests`, `@EnableMethodSecurity`, `@PreAuthorize`, `hasRole` vs `hasAuthority`, IDOR/BOLA, principal extraction, least privilege.

**Tasks:**

1. Enable method security using `@EnableMethodSecurity`.
2. Define an explicit route authorization matrix. Suggested starting policy:

   | Endpoint | Access |
   |---|---|
   | `POST /api/v1/users` | Public registration |
   | `POST /api/v1/auth/login` | Public |
   | OAuth login/callback routes | Public protocol entry/callback |
   | `GET /api/v1/labs`, `GET /api/v1/labs/{id}` | Authenticated (confirm product requirement) |
   | `GET /api/v1/equipment/**` | Authenticated (confirm product requirement) |
   | Lab/equipment create, update, delete | `ADMIN` |
   | `POST /api/v1/bookings` | Authenticated `USER` or permitted `ADMIN` |
   | `GET /api/v1/bookings/me` | Authenticated |
   | Booking detail/cancel | Authenticated + ownership (or explicitly permitted admin) |
   | Booking approve/reject | `ADMIN` plus business constraints |
   | All unlisted API routes | Deny by default |

3. Use `hasRole("ADMIN")` consistently with `ROLE_ADMIN`; do not mix role prefixes accidentally.
4. Derive the current local user ID from the authenticated principal. Do not accept `userId` from the booking-create request or `/bookings/me` query parameters.
5. Update booking creation so the authenticated user becomes the booking owner. The request should contain booking data only (equipment ID, start/end, note), not the user ID.
6. Enforce ownership in the service layer for read, update, and cancel operations. Decide and document whether unauthorized access returns `403` or a privacy-preserving `404`; apply consistently.
7. Enforce business state transitions in the service layer:
   - Only permitted booking statuses can be cancelled.
   - Only permitted statuses can be approved/rejected.
   - An admin must not approve/reject their own booking if that is a project rule.
8. Keep the overlapping-booking validation for the same user and equipment, and exclude cancelled/rejected statuses from the conflict check if the business rules say they no longer reserve the equipment.
9. Prevent privilege escalation:
   - Registration always assigns `USER`.
   - Profile update DTOs must not bind `role`, `enabled`, or other privileged fields.
   - Role changes require a dedicated, explicitly admin-protected operation (may be deferred, but no public route may expose it).
10. Add method-level authorization for sensitive service operations where it provides defense in depth. Avoid relying only on controller URL rules.
11. Ensure authorization checks happen against the correct local account, not merely untrusted request values or external provider claims.

**Files (suggested):**

- `security/SecurityUtils.java` or a principal accessor
- `BookingService.java`
- `CreateBookingRequest.java`
- `BookingController.java`
- `SecurityConfig.java`
- Relevant lab/equipment services and controllers

**Verification:**

- User A cannot read or cancel User B's booking.
- A normal user cannot mutate labs/equipment or approve/reject bookings.
- Registration/profile update cannot grant `ADMIN`.
- An admin cannot perform prohibited self-approval.
- Booking overlap and status rules are enforced server-side.

---

## Sub-phase 4.5 — Refresh tokens, rotation, revocation, and logout

**Goal:** Provide a safe way to obtain new access tokens and terminate a login session/device.

**Concepts:** access vs refresh token, rotation, token theft/reuse detection, revocation, token families, logout semantics, CSRF implications.

**Tasks:**

1. Implement refresh tokens as cryptographically random opaque values, not access tokens and not necessarily JWTs.
2. Persist only a secure hash of each refresh token. Associate it with:
   - local user
   - token family/session identifier
   - creation and expiry timestamps
   - last-used/rotated timestamp
   - revocation timestamp/reason
   - optional device/session metadata that does not contain secrets
3. On refresh:
   - Validate the presented token by comparing its hash safely.
   - Reject expired or revoked tokens.
   - Revoke the old token and issue a new refresh token (rotation).
   - Issue a new short-lived access token.
   - Detect reuse of an already-rotated token and revoke the associated token family.
4. Implement logout/revocation:
   - Revoke the current refresh-token family/session.
   - Clear the refresh cookie if cookies are used.
   - Document that an already-issued stateless access token may remain valid until its short expiry unless a denylist/introspection strategy is added.
5. Support logout from one device/session. Add an all-sessions logout only if required by product scope.
6. If refresh tokens are in cookies, set `HttpOnly`, `Secure`, and appropriate `SameSite`; implement CSRF protection for cookie-authenticated refresh/logout operations.
7. Add cleanup/retention for expired token records.
8. Never log raw refresh tokens or access tokens.

**Files (suggested):**

- `domain/RefreshToken.java`
- `repository/RefreshTokenRepository.java`
- `service/RefreshTokenService.java`
- refresh-token migration
- `AuthController.java` (refresh/logout endpoints)

**Verification:**

- Refresh produces a new access token and rotates the refresh token.
- Reusing an old rotated refresh token is rejected and triggers the documented family-revocation behavior.
- Logout revokes the relevant refresh session.
- Expired/revoked refresh tokens cannot be used.
- The documented access-token-after-logout behavior is tested.

---

## Sub-phase 4.6 — OAuth 2.0 / OpenID Connect login

**Goal:** Allow users to authenticate through a supported external identity provider while keeping local roles and authorization under this application's control.

**Initial provider:** Google, if confirmed by the project requirements. Keep provider-specific setup isolated so another OIDC provider can be added later.

**Concepts:** OAuth 2.0 vs OpenID Connect, Authorization Code flow, PKCE, authorization request, callback, state, nonce, ID token vs access token, issuer/audience validation, account linking.

**Tasks:**

1. Confirm the provider and required redirect/callback URLs. Register the application in the provider's developer console.
2. Add the Spring Security OAuth2 Client dependency compatible with the project's Spring Boot version.
3. Store client ID and client secret in environment-specific secret management. Do not commit credentials.
4. Configure the provider registration and redirect URI using externalized configuration.
5. Use Authorization Code flow; use PKCE where supported/required. Rely on the framework's protocol handling rather than implementing OAuth redirects and token validation manually.
6. Validate the OIDC identity token and required claims (issuer, audience, signature, expiry, subject, nonce where applicable).
7. Identify external accounts by the stable provider + provider subject (`sub`), not email alone.
8. Add a provider-account link table/entity, for example:
   - local user ID
   - provider name/issuer
   - provider subject
   - linked timestamp
   - unique constraint on provider + subject
9. On successful external login:
   - Find the existing linked external identity.
   - If not linked, apply a safe account-linking policy.
   - Do not automatically link accounts solely because email strings match unless the provider's verified-email claim and the application's explicit linking policy permit it.
   - Create a local account only if product policy permits it.
   - Assign `USER` by default.
   - Never accept `ADMIN` from provider claims.
10. After successful OIDC login, issue this application's own access token and refresh token using the same token services as local password login.
11. Keep OAuth provider tokens server-side only when the application genuinely needs to call that provider's APIs. Do not return Google access tokens as API credentials.
12. Configure safe failure handling and prevent open redirects. Only redirect to allowlisted application URLs.
13. Document account linking, unlinking, duplicate email, deleted provider account, and provider outage behavior.

**Files (suggested):**

- OAuth2 client configuration in `SecurityConfig.java` or a dedicated config class
- `domain/ExternalIdentity.java`
- `repository/ExternalIdentityRepository.java`
- `service/OAuth2LoginService.java` or an OIDC success handler
- provider configuration in `application.yml` using environment variables
- database migration for external identities

**Verification:**

- Successful provider login maps to the correct local user.
- Unknown provider subject follows the documented create/link policy.
- Unverified email cannot silently take over an existing local account.
- Provider identity cannot grant `ADMIN`.
- Invalid state/nonce, invalid issuer/audience, and failed callback are rejected.
- Successful OAuth login issues the application's own token pair.

---

## Sub-phase 4.7 — Security tests, threat checks, and interview readiness

**Goal:** Prove that authentication, authorization, token lifecycle, and OAuth login work and fail safely.

**Concepts:** `MockMvc`, Spring Security test support, `@WithMockUser`, `@WithUserDetails`, JWT test support, integration testing, negative tests, threat modelling.

**Tasks:**

1. Add `spring-security-test` if not already present.
2. Use unit tests for pure services and integration tests for filter-chain behavior. Use real test signing keys and test provider configuration; never production secrets.
3. Test authentication:
   - Anonymous request to protected endpoint → `401`.
   - Correct local credentials → token pair issued.
   - Wrong password and unknown email → equivalent public failure behavior.
   - Invalid, expired, malformed, tampered, wrong-issuer, and wrong-audience JWT → `401`.
4. Test authorization:
   - `USER` calling admin endpoint → `403`.
   - `ADMIN` calling permitted admin endpoint → success.
   - Unknown/unlisted endpoint is not accidentally exposed.
5. Test ownership and business rules:
   - User A cannot access/cancel User B's booking.
   - User A can access/cancel their own booking when its state allows it.
   - Client-supplied `userId` cannot change booking ownership.
   - Booking overlap validation works, including cancelled/rejected booking policy.
6. Test privilege escalation:
   - Registration with `role=ADMIN` is rejected or safely stored as `USER`.
   - Profile update cannot modify role or account status.
   - OAuth claims cannot assign `ADMIN`.
7. Test refresh lifecycle:
   - Rotation works.
   - Reuse detection works.
   - Revoked/expired refresh token fails.
   - Logout revokes the correct token family.
8. Test OAuth:
   - Successful OIDC login.
   - Invalid state/nonce and invalid claims.
   - Duplicate/unverified email linking behavior.
   - Provider failure behavior.
9. Test CSRF and CORS according to the chosen token transport. Do not merely assert that CSRF is disabled; prove the selected design is safe for its intended client.
10. Add rate limiting / brute-force mitigation for login and refresh endpoints, or document the infrastructure control that provides it.
11. Run `mvnw test` and any project-required checks.
12. Update the Chapter 4 interview notes and `PROJECT-STATUS.md`.

**Suggested test file groups:**

- `security/SecurityIntegrationTest.java`
- `security/JwtAuthenticationTest.java`
- `security/RefreshTokenIntegrationTest.java`
- `security/OAuth2LoginIntegrationTest.java`
- `service/BookingAuthorizationTest.java`

---

## Definition of done

- [ ] Database-backed local users authenticate successfully.
- [ ] Passwords are hashed with a suitable adaptive password encoder.
- [ ] JWT access tokens are signed and validated correctly.
- [ ] Token issuer, audience, signature, expiry, and algorithm are validated.
- [ ] Refresh tokens are securely stored, rotated, and revocable.
- [ ] Logout behavior and access-token expiry implications are documented and tested.
- [ ] OAuth 2.0 / OIDC login works with the selected provider.
- [ ] External identities map to local users using provider + subject.
- [ ] Local roles remain authoritative; external login cannot grant `ADMIN`.
- [ ] Role-based authorization is implemented (`USER`, `ADMIN`).
- [ ] Booking ownership is enforced server-side.
- [ ] Users cannot elevate their own privileges.
- [ ] Admin-only operations are protected.
- [ ] CSRF/CORS decisions match the actual token transport.
- [ ] Security tests cover allowed and denied behavior, including negative cases.
- [ ] Secrets and tokens are not committed or logged.
- [ ] The developer can explain the filter chain, authentication vs authorization, JWT claims/signatures/expiry, refresh rotation, OAuth vs OIDC, CSRF, and IDOR/BOLA prevention.

---

## Out of scope unless the parent plan requires it

- Frontend login pages and client-side token storage/refresh implementation.
- Social providers beyond the first selected OIDC provider.
- Multi-factor authentication.
- Enterprise SSO/SAML.
- Distributed token introspection or a centralized identity platform.
- Redis-based token/session infrastructure unless deployment scale requires it.

Do not add these simply for complexity. Record them as future extensions.

---

## Suggested execution order

1. **4.1** Security foundation and API filter chain.
2. **4.2** Local accounts and password hashing.
3. **4.3** JWT access-token authentication.
4. **4.4** Authorization, ownership, and privilege-escalation protection.
5. **4.5** Refresh tokens, rotation, revocation, and logout.
6. **4.6** OAuth 2.0 / OIDC login.
7. **4.7** Security tests, threat checks, and interview readiness.

After 4.7 is complete, review the parent plan and move to the next project phase.

---

## Implementation notes and version checks

- Confirm the exact Spring Boot and Spring Security versions before selecting dependencies or copying configuration examples. APIs and DSL details can differ by version.
- Prefer Spring Security's supported Resource Server JWT validation and OAuth2 Client/OIDC features over hand-written filters, signature validation, or OAuth protocol code.
- Keep package paths consistent with the actual project root package. The previous draft mixed `com.labvault...` and `com.labvault...` subpackage paths; verify the real package name before creating files.
- Keep DTOs narrow: never bind entities directly from request JSON for registration, profile updates, booking creation, or role changes.
- Use `Instant` consistently for persisted timestamps if that is the project's existing convention. Ensure all overlap checks and date-time comparisons use the same time-zone model.
- Keep authentication, authorization, booking business rules, and persistence responsibilities separate. Controllers should remain thin.
- Before production deployment, review TLS, secret rotation, database backups, dependency updates, audit logging, rate limiting, and operational alerting.
