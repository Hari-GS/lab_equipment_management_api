# LabVault — Phase 3 Detailed Plan: Persistence with PostgreSQL (Book Chapter 3)

> **Companions:** `PROJECT-REQUIREMENTS.md` §6.3 (book mapping + interview list), `PHASE-PLAN.md` (Phase 3 abstract scope), `PHASE-2-DETAILED-PLAN.md` (how you got here).
> **How to use:** Do the sub-phases **in order**. Each has *Do / Check / Learn*. Commit at the end of every sub-phase — you will add dependencies, break things, fix them, and git is your safety net.
> **Estimated effort:** 4–6 focused sessions.
> **Explicit non-goals:** no security (that's Phase 4), no frontend, no R2DBC/WebFlux, no Lombok, no virtual threads, no Docker Compose (that's Phase 7). Testcontainers is **not** added in this phase (the book puts it in the testing chapter, Phase 9 in the book mapping).
> **Starting state (verified):** Phase 2 complete — base package `com.labvault.api`, main class `LabVaultApplication`, web layer with DTOs, validation, exception handler, `/api/v1/health`, pagination on a list endpoint, no persistence yet. Your `pom.xml` has `spring-boot-starter` + `spring-boot-starter-web` + DevTools + `spring-boot-starter-test` (test scope).

**Prerequisite checkpoint:** You need a running PostgreSQL instance on `localhost:5432`, database `labvault`, user `labvault`, password `labvault` (or your own values). See Step 3.0 for how to get one. If you don't have PostgreSQL yet, stop and get it first — this phase cannot start without the database.

---

## Sub-phase 3.0 — Add JPA starter, PostgreSQL driver, Flyway

**Goal:** Add exactly the three persistence dependencies, configure `ddl-auto=none`, and verify the app still starts (with Flyway initializing an empty `flyway_schema_history`).

**Do:**
1. Edit `pom.xml`. Add three dependencies **after** `spring-boot-starter-web`, in this order:
   ```xml
   <!-- Spring Data JPA + Hibernate (JPA API, Hibernate ORM, spring-data-jpa) -->
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-data-jpa</artifactId>
   </dependency>

   <!-- PostgreSQL JDBC driver (runtime scope is fine) -->
   <dependency>
       <groupId>org.postgresql</groupId>
       <artifactId>postgresql</artifactId>
       <scope>runtime</scope>
   </dependency>

   <!-- Flyway: versioned migrations -->
   <dependency>
       <groupId>org.flywaydb</groupId>
       <artifactId>flyway-core</artifactId>
   </dependency>
   ```
   Do **not** add version numbers — Spring Boot's dependency management pins them.
2. Edit `src/main/resources/application.properties`. Add:
   ```properties
   spring.datasource.url=jdbc:postgresql://localhost:5432/labvault
   spring.datasource.username=labvault
   spring.datasource.password=labvault
   spring.datasource.driver-class-name=org.postgresql.Driver
   spring.jpa.hibernate.ddl-auto=none
   spring.jpa.show-sql=true
   spring.jpa.properties.hibernate.format_sql=true
   spring.flyway.enabled=true
   spring.flyway.locations=classpath:db/migration
   spring.flyway.baseline-on-migrate=true
   ```
3. Get a PostgreSQL instance. Options:
   - **Docker (easiest, throwaway):** from your terminal (outside the project folder):
     ```
     docker run -d --name labvault-pg -e POSTGRES_DB=labvault -e POSTGRES_USER=labvault -e POSTGRES_PASSWORD=labvault -p 5432:5432 postgres:16
     ```
     (Or any recent Postgres image.) Check with `docker ps`. Remember to stop it when you're done (`docker rm -f labvault-pg`) — the formal Docker Compose is Phase 7.
   - **Installed Postgres:** use your local installation (check `psql --version`). If missing, install PostgreSQL or use Docker.
4. Create the database (if it doesn't exist):
   - Docker: `docker exec -it labvault-pg psql -U labvault -d postgres -c "CREATE DATABASE labvault;"`
   - Or run `psql -U labvault -h localhost -d postgres -c "CREATE DATABASE labvault;"`
5. Run `.\mvnw.cmd clean test` → expect **green** (context loads; Flyway runs but there are no migration scripts yet, so only `flyway_schema_history` is created).
6. Run `.\mvnw.cmd spring-boot:run` → the startup log will contain Flyway lines:
   ```
   INFO  [org.flywaydb.core.migration] Successfully applied 0 migrations
   ```
   (or "Successfully applied 1 migration" if you already added one).
7. Inspect the DB to confirm Flyway initialized the schema history table:
   - In Docker: `docker exec -it labvault-pg psql -U labvault -d labvault -c "\dt"` → you'll see `flyway_schema_history` (plus nothing else).
8. Commit: `feat: add JPA starter, PostgreSQL driver, Flyway; ddl-auto=none`

**Check:** `clean test` green; app starts with Flyway present; `flyway_schema_history` table exists; **no user/lab/equipment/booking tables yet**.

**Learn / modern practices:**
- `ddl-auto=none` is deliberate: the schema is managed by versioned migrations (Flyway), not Hibernate's schema generation. Hibernate will never create/modify tables; it only reads/writes. This is the production-ready choice for the project.
- Why Flyway and not Hibernate DDL? Versioned, reviewable, idempotent, works on any environment, supports rollbacks and repair. The book recommends Flyway/Liquibase before treating the schema as deployable.
- `flyway.baseline-on-migrate=true` lets you bootstrap a brand-new database even if it already has a `flyway_schema_history` — handy if you recreate the DB and lose the history table but keep data (not needed here, but a safety net).
- Secrets: the password `labvault` is now in `application.properties`. For now that's a **local dev convenience**. Do **not** commit a real password later: for Phase 7+, move credentials to environment variables or a gitignored `.env`. For Phase 3, a fixed local dev password is acceptable but record the decision in `PROJECT-STATUS.md`. Also add `.env` to `.gitignore` if you create one (check your `.gitignore`; Initializr's typically doesn't include `.env` — add it).

**Commit:** `feat: add spring-boot-starter-data-jpa, postgresql, flyway-core; configure ddl-auto=none`

---

## Sub-phase 3.1 — Design and create the four entities

**Goal:** Create JPA entities `User`, `Lab`, `Equipment`, `Booking` with deliberate mapping: PK strategy, nullable constraints, unique constraints, FK relationships with chosen owning sides, cascade/fetch behavior, and `java.time.Instant` for all timestamps.

**Do:**
1. Create the package `src/main/java/com/labvault/api/domain` (or a `persistence` package). Keep domain entities under this package; services/ports will consume them in later sub-phases.
2. Create an enum for user roles and equipment/booking statuses, e.g.:
   ```java
   public enum UserRole { USER, ADMIN }
   public enum EquipmentStatus { AVAILABLE, MAINTENANCE, RETIRED }
   public enum BookingStatus { PENDING, APPROVED, REJECTED, CANCELLED }
   ```
   (One file per enum, in the same package.)
3. Create the four entity classes. For each, write the code with these exact decisions:

**Entity: `User`**
```java
@Entity
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
```
(Plus `@PrePersist`/`@PreUpdate` or a shared lifecycle callback to set `createdAt`/`updatedAt`. See note below.)

**Entity: `Lab`**
```java
@Entity
public class Lab {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private String building;

    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @OneToMany(mappedBy = "lab", fetch = FetchType.LAZY)
    private List<Equipment> equipment = new ArrayList<>();
}
```
(Note: `building` is required per §2.2 "name, building, description" with description optional. I set `building` nullable=false.)

**Entity: `Equipment`**
```java
@Entity
public class Equipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lab_id", nullable = false)
    private Lab lab;

    @Column(nullable = false, length = 100)
    private String name;

    private String description;

    @Column(unique = true, length = 50)
    private String assetTag;   // optional but unique when present

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EquipmentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<Booking> bookings = new ArrayList<>();
}
```

**Entity: `Booking`**
```java
@Entity
public class Booking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    private String requestNote;

    private Long reviewedBy;   // optional administrator id (not a relationship; avoids eager-load of User)

    private Instant reviewedAt; // nullable

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Version
    private Long version;   // optimistic locking (Phase 3.9)
}
```

**Rules to follow and record in `PROJECT-STATUS.md`:**
- **Owning sides:** `Equipment.lab` (ManyToOne, `lab_id` FK), `Booking.user` (ManyToOne, `user_id`), `Booking.equipment` (ManyToOne, `equipment_id`). The inverse sides (`Lab.equipment`, `User.bookings`, `Equipment.bookings`) use `mappedBy` and hold no FK columns.
- **No `CascadeType.ALL`** anywhere. The collections (`Lab.equipment`, `Equipment.bookings`, etc.) are LAZY and have no cascade. Saves/updates go through service/repository operations. If you need cascade for a specific use case later (e.g., lab delete deleting its equipment), add it deliberately with a comment — don't add blanket cascade.
- **All associations LAZY** (`FetchType.LAZY` on `@ManyToOne` and `@OneToMany`). This avoids eager loading and N+1 later.
- **Timestamps:** Use `Instant` for all time fields. Set `createdAt`/`updatedAt` in `@PrePersist`/`@PreUpdate` callbacks (or an `@EntityListeners` class). Simplest concrete approach: add a small `TimeEntity` or just inline the callbacks in each entity:
  ```java
  @PrePersist
  void onCreate() { this.createdAt = Instant.now(); this.updatedAt = Instant.now(); }
  @PreUpdate
  void onUpdate() { this.updatedAt = Instant.now(); }
  ```
  (For entities with `@Version` like Booking, also ensure version increment is handled by Hibernate; `updatedAt` should update on every update.)
- **Enums** stored as `EnumType.STRING` (name of enum constant) so the schema stays readable and order doesn't matter.
- **Booking.status** starts as a plain enum field (no lifecycle transitions yet) — transitions and state machine rules come in Phase 5.
- **Booking.reviewedBy** as `Long` (administrator id) — deliberately *not* a `@ManyToOne` to `User`. Reason: the audit field shouldn't force loading the administrator entity; it's denormalized for the review record.
- **Id generation:** `GenerationType.IDENTITY` (PostgreSQL sequences; simplest).
- Compile check: `.\mvnw.cmd clean compile` → must be green.

**Check:** All four entities compile; no JPA mapping exceptions at startup; app still starts (Hibernate validates nothing at startup by default in this setup since `ddl-auto=none`).

**Learn / interview notes:**
- *"JPA entity vs DTO vs POJO"* — an entity is a persistent domain object mapped to a table; a DTO is a data carrier for the API layer. Never serialize an entity directly to the API response (would leak internals like `version` field, lazy collections, etc.). The mapping step is explicit: entity → DTO at the service/controller boundary.
- *"Owning side"* — the side that owns the FK. Here `Equipment.lab` owns the `lab_id` column; the inverse `Lab.equipment` is just a navigation view. Similarly `Booking.user` and `Booking.equipment` own the FKs.
- *"No blanket cascade"* — cascade on collections can cause accidental deletes/loads (e.g., deleting a lab might delete all equipment if you set `CascadeType.REMOVE`). Be explicit where you need it, with a business reason.

**Commit:** `feat: create User, Lab, Equipment, Booking entities with deliberate mappings`

---

## Sub-phase 3.2 — Flyway migration V1: initial schema

**Goal:** Create the schema with Flyway so the entities have real tables, constraints, and indexes. Hibernate with `ddl-auto=none` will not create tables.

**Do:**
1. Create `src/main/resources/db/migration/V1__initial_schema.sql`. Write SQL that matches the entities:
   ```sql
   -- users
   CREATE TABLE users (
       id BIGSERIAL PRIMARY KEY,
       full_name VARCHAR(100) NOT NULL,
       email VARCHAR(255) NOT NULL UNIQUE,
       password_hash VARCHAR(255) NOT NULL,
       role VARCHAR(20) NOT NULL,
       created_at TIMESTAMP NOT NULL,
       updated_at TIMESTAMP NOT NULL
   );

   -- labs
   CREATE TABLE labs (
       id BIGSERIAL PRIMARY KEY,
       name VARCHAR(100) NOT NULL,
       building VARCHAR(255) NOT NULL,
       description VARCHAR(1000),
       created_at TIMESTAMP NOT NULL,
       updated_at TIMESTAMP NOT NULL
   );

   -- equipments
   CREATE TABLE equipments (
       id BIGSERIAL PRIMARY KEY,
       lab_id BIGINT NOT NULL REFERENCES labs(id),
       name VARCHAR(100) NOT NULL,
       description VARCHAR(1000),
       asset_tag VARCHAR(50) UNIQUE,
       status VARCHAR(20) NOT NULL,
       created_at TIMESTAMP NOT NULL,
       updated_at TIMESTAMP NOT NULL
   );

   -- bookings
   CREATE TABLE bookings (
       id BIGSERIAL PRIMARY KEY,
       user_id BIGINT NOT NULL REFERENCES users(id),
       equipment_id BIGINT NOT NULL REFERENCES equipments(id),
       start_at TIMESTAMP NOT NULL,
       end_at TIMESTAMP NOT NULL,
       status VARCHAR(20) NOT NULL,
       request_note VARCHAR(1000),
       reviewed_by BIGINT,
       reviewed_at TIMESTAMP,
       created_at TIMESTAMP NOT NULL,
       updated_at TIMESTAMP NOT NULL,
       version BIGINT NOT NULL DEFAULT 0   -- for @Version optimistic locking
   );
   ```
   Notes:
   - Use `TIMESTAMP` (PostgreSQL accepts `TIMESTAMP` without time zone; Hibernate stores `Instant` as `TIMESTAMP` by default). If you want `TIMESTAMPTZ`, use `TIMESTAMPTZ` and set the Hibernate timezone. For simplicity use `TIMESTAMP`.
   - Add a check constraint for booking `start_at < end_at`? That's a business rule (§3.1.8) that is often enforced in service layer, not DB. I'll leave it out of V1 to keep it simple; mention in notes that a DB check constraint can be added later if desired.
   - Create indexes for common queries (e.g., `idx_bookings_user_id`, `idx_bookings_equipment_id`, `idx_equipments_lab_id`). Add:
     ```sql
     CREATE INDEX idx_equipments_lab_id ON equipments(lab_id);
     CREATE INDEX idx_bookings_user_id ON bookings(user_id);
     CREATE INDEX idx_bookings_equipment_id ON bookings(equipment_id);
     CREATE INDEX idx_bookings_status ON bookings(status);
     CREATE INDEX idx_equipments_status ON equipments(status);
     ```
2. Run `.\mvnw.cmd clean test` → should still be green. Run `.\mvnw.cmd spring-boot:run` → Flyway will now apply V1 (check log for "Successfully applied 1 migration"). Then query the DB:
   - Docker: `docker exec -it labvault-pg psql -U labvault -d labvault -c "\dt"` → you should see `users`, `labs`, `equipments`, `bookings` tables.
   - Also check `flyway_schema_history` has one row.
3. Commit: `feat: Flyway V1 migration creating users, labs, equipments, bookings`

**Check:** All four tables exist with the right columns, constraints, and indexes. Hibernate can start (it validates its mappings against the schema? No validation by default; it only checks at first use). Do a quick manual insert to confirm schema works:
   - Docker: `docker exec -it labvault-pg psql -U labvault -d labvault -c "INSERT INTO users (full_name, email, password_hash, role, created_at, updated_at) VALUES ('Test', 't@t.com', 'x', 'USER', now(), now()) RETURNING id;"` → should return an id.
   (Don't commit data.)

**Learn / interview notes:**
- *"Why Flyway over Hibernate DDL?"* — versioned, reviewable, environment-agnostic; Hibernate's `ddl-auto=create-drop` etc. is for local experiments only.
- *"The schema must match the entities exactly."* — any mismatch (column type, nullable, unique) will fail at runtime with SQL errors. This is the "compile time" of the schema; you verify by running queries.

---

## Sub-phase 3.3 — Repositories

**Goal:** Create Spring Data repositories for the four entities with derived query methods and custom `@Query` methods. Use `Page`/`Slice` where appropriate. Demonstrate Query By Example once (in a test, not as default).

**Do:**
1. Create package `src/main/java/com/labvault/api/persistence` (or reuse domain package). Create these interfaces:
   ```java
   public interface UserRepository extends JpaRepository<User, Long> {
       Optional<User> findByEmail(String email);
       boolean existsByEmail(String email);
   }

   public interface LabRepository extends JpaRepository<Lab, Long> {
       Page<Lab> findByNameContainingIgnoreCase(String name, Pageable pageable);
       List<Lab> findByBuilding(String building); // derived, no pagination? use Page instead
       // better: Page<Lab> findByBuilding(String building, Pageable pageable);
   }

   public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
       Page<Equipment> findByLabId(Long labId, Pageable pageable);
       Page<Equipment> findByLabIdAndStatus(Long labId, EquipmentStatus status, Pageable pageable);
       @Query("select e from Equipment e left join fetch e.lab where e.lab.id = :labId")
       Page<Equipment> findByLabFetchJoin(@Param("labId") Long labId, Pageable pageable);
       // also: List<Equipment> findByStatus(EquipmentStatus status);
   }

   public interface BookingRepository extends JpaRepository<Booking, Long> {
       Page<Booking> findByUserId(Long userId, Pageable pageable);
       List<Booking> findByUserIdAndStatus(Long userId, BookingStatus status);
       @Query("select b from Booking b where b.equipment.id = :equipmentId and b.status in :statuses")
       List<Booking> findByEquipmentIdAndStatusIn(@Param("equipmentId") Long equipmentId, @Param("statuses") Collection<BookingStatus> statuses);
   }
   ```
   Important details:
   - `findByEmail` returns `Optional<User>` (there should be at most one user per email).
   - Use `Pageable` parameter to control pagination/sorting. Spring Data converts `PageRequest.of(0, 20)` or `?page=0&size=20&sort=name,asc` into a `Pageable` parameter if you add a `Pageable` parameter to the controller method (see Phase 2's LabsController pagination already done).
   - Custom `@Query` with `left join fetch` for Equipment→Lab to avoid N+1 when listing equipment with lab names.
   - Query By Example: create a test for `LabRepository` using `Example.of(new Lab())` (or with a name) to prove probe search works. Keep it in a test class, not as a production method.
2. Run `.\mvnw.cmd clean test` → green (context loads with repositories registered).
3. Commit: `feat: create repositories with derived queries, @Query fetch join, pagination`

**Check:** All repository interfaces compile; beans for each repository are created (in startup logs you'd see `Spring Data JPA repositories` or via `ApplicationContext.getBean`). Write a tiny smoke test: autowire `LabRepository` and assert it's not null (e.g., in a `@SpringBootTest` that injects the repository and checks `getClass().isInterface()`). Better: just rely on `clean test` to prove wiring; the real verification comes in the vertical slices.

**Learn / interview notes:**
- *"Derived queries"* — method names are parsed: `findByEmail`, `findByLabId`, etc. `IgnoreCase`, `Containing`, `In` are common modifiers.
- *"Custom @Query"* — JPQL. `left join fetch` is a fetch join — fetches the association eagerly for that query without N+1. Good for one-to-one/many-to-one.
- *"Query By Example (QBE)"* — an alternative to queries; probe an example object to match. It's niche; don't use by default.
- *"Page vs Slice"* — `Page` returns total count (extra count query); `Slice` doesn't (more efficient when you just need "next page exists"). For Phase 3, use `Page` on list endpoints.

---

## Sub-phase 3.4 — Service layer + DTO mapping + @Transactional

**Goal:** Put business logic in services with explicit `@Transactional` boundaries; map between DTOs and entities without exposing entities to controllers.

**Do:**
1. Create package `src/main/java/com/labvault/api/service`.
2. Create DTOs for the vertical slices (reuse existing DTOs where possible). Add new DTOs:
   - `LabDto` (record: `Long id`, `String name`, `String building`, `String description`, `Instant createdAt`, `Instant updatedAt`)
   - `EquipmentDto` (record: `Long id`, `String name`, `String labName`, `String status`, `Instant createdAt`, `Instant updatedAt`)
3. Create mappers. Since we avoid extra dependencies (no MapStruct), write small mapper classes (e.g., `LabMapper` with static methods or a class with instance methods):
   ```java
   public class LabMapper {
       public LabDto toDto(Lab lab) {
           return new LabDto(lab.getId(), lab.getName(), lab.getBuilding(), lab.getDescription(),
                   lab.getCreatedAt(), lab.getUpdatedAt());
       }
       public Lab toEntity(LabDto dto) {
           Lab lab = new Lab();
           lab.setName(dto.name()); ... // setters needed on entities
           return lab;
       }
   }
   ```
   (Entities need setters or constructor-based creation; I'll add setters to the entities in a later step if not present. Since I wrote entity fields as private without setters in 3.1, I need to add setters/constructors. I'll handle this in the service step: add simple setters to the entity classes.)
4. Create services:
   - `LabService`:
     ```java
     @Service
     public class LabService {
         private final LabRepository labRepository;
         private final LabMapper labMapper;

         public LabService(LabRepository labRepository, LabMapper labMapper) { ... }

         @Transactional
         public LabDto createLab(LabDto dto) {
             Lab lab = labMapper.toEntity(dto);
             labRepository.save(lab);
             return labMapper.toDto(labRepository.findById(lab.getId()).orElseThrow());
         }

         @Transactional(readOnly = true)
         public Page<LabDto> listLabs(Pageable pageable) {
             return labRepository.findAll(pageable).map(labMapper::toDto);
         }

         @Transactional(readOnly = true)
         public LabDto getLabById(Long id) {
             return labRepository.findById(id)
                 .map(labMapper::toDto)
                 .orElseThrow(() -> new ResourceNotFoundException("Lab not found: " + id));
         }
     }
     ```
   - `EquipmentService` similarly, with `getById` using a fetch join (to get lab details without N+1).
5. Add `@Transactional` boundaries: write operations → `@Transactional` (read/write allowed); read operations → `@Transactional(readOnly = true)`. This is the explicit transaction boundary rule (service layer, not controller).
6. Add setters to the entities (if they don't exist). Simple, explicit setters are fine for now; avoid Lombok per §10.4. Alternatively add constructor + no-args for JPA, plus setters for mutation. I'll say: add a no-arg constructor (required by JPA) and setters for the fields you need to mutate. Keep it minimal.

**Check:** `.\mvnw.cmd clean test` green. A unit test for `LabMapper` (pure JUnit, no Spring) to prove mapping works. Also a service test with Mockito? That's more work; at minimum, mapper test.

**Commit:** `feat: service layer with @Transactional, DTO mappers, entity setters`

---

## Sub-phase 3.5 — Vertical slice 1: Lab CRUD endpoints

**Goal:** Expose lab creation, listing (paginated), and detail through controllers that stay thin (delegating to `LabService`) and use the existing DTOs, validation, and exception handling from Phase 2.

**Do:**
1. Create `src/main/java/com/labvault/api/controller/LabController.java`:
   ```java
   @RestController
   @RequestMapping("/api/v1/labs")
   public class LabController {
       private final LabService labService;

       public LabController(LabService labService) { this.labService = labService; }

       @PostMapping
       public ResponseEntity<LabDto> createLab(@RequestBody @Valid LabCreateRequest request) {
           LabDto created = labService.createLab(toDto(request));
           return ResponseEntity.status(HttpStatus.CREATED).body(created); // 201, no Location header needed (or add)
       }

       @GetMapping
       public Page<LabDto> listLabs(@PageableDefault(size = 20, sort = "id") Pageable pageable) {
           return labService.listLabs(pageable);
       }

       @GetMapping("/{id}")
       public LabDto getLab(@PathVariable Long id) {
           return labService.getLabById(id); // throws ResourceNotFoundException -> 404 via GlobalExceptionHandler
       }
   }
   ```
   Note: reuse the `LabCreateRequest` from Phase 2 (which has validation annotations). Convert request DTO to `LabDto` in the controller (a small `toDto` private method or in the service).
2. Wire `LabService` dependencies: create `LabDto` from `LabCreateRequest` (manual mapping in controller or a small helper).
3. Run `.\mvnw.cmd clean test` → green.
4. Run app with DB, and test endpoints via curl:
   - `curl -X POST -H "Content-Type: application/json" -d '{"name":"Lab A","building":"Bldg 1","description":"desc"}' http://localhost:8080/api/v1/labs` → 201 with body containing id.
   - `curl http://localhost:8080/api/v1/labs` → `Page` JSON with the created lab.
   - `curl http://localhost:8080/api/v1/labs/1` → lab details.
   - `curl http://localhost:8080/api/v1/labs/999` → 404 (from `ResourceNotFoundException`).
5. Commit: `feat: Lab vertical slice (create, list paged, get by id)`

**Check:** All three endpoints work; status codes correct (201 for create, 200 for list/get, 404 for missing); error payload is consistent.

---

## Sub-phase 3.6 — Vertical slice 2: Equipment with lab relationship

**Goal:** Create equipment for a lab, list equipment (optionally filtered by lab), get equipment by id (with lab details via fetch join).

**Do:**
1. Create `EquipmentController` under `/api/v1/equipment`:
   - `POST /api/v1/equipment` with body containing `name`, `description`, `labId`, `status` (or create via service with lab reference). Return 201.
   - `GET /api/v1/equipment` with optional query params `labId`, `status`, pagination (reuse Pageable).
   - `GET /api/v1/equipment/{id}` — use `findByIdFetchLab` to fetch equipment + lab in one query (avoid N+1).
2. Create `EquipmentService` with methods:
   - `createEquipment(EquipmentCreateRequest)` → loads lab (throws 404 if lab missing), creates Equipment with lab, status default AVAILABLE, saves.
   - `list(Pageable, labId, statusFilter)` → uses repository methods with filters.
   - `getById(Long id)` → uses `findByIdFetchJoin` to get equipment with lab name.
3. Add `EquipmentDto` with `labName` (from fetched lab). Map to DTO.
4. Test via curl: create lab (from 3.5), then create equipment with that labId; list equipment (see labName); get equipment by id (see labName without N+1 — check SQL logs that only one query was run for the detail endpoint).
5. Commit: `feat: Equipment vertical slice (create, list with lab filter, get with lab fetch join)`

**Check:** Equipment creation references existing lab; listing shows equipment with lab name; no N+1 for the detail fetch (you can observe in logs: the `findByIdFetchJoin` query joins labs).

---

## Sub-phase 3.7 — Vertical slice 3: Booking creation and retrieval (temporary dev-only)

**Goal:** Add booking endpoints **without authorization** (explicitly temporary), using a clearly marked dev-only approach: derive the user from a request parameter or header (temporary), because security comes in Phase 4. The requirements explicitly say: "temporary dev-only approach before Chapter 4 security; explicitly not authorization."

**Do:**
1. Create `BookingCreateRequest` DTO: `equipmentId`, `startAt`, `endAt`, optional `requestNote`. Add validation: startAt before endAt (custom validation in service or `@AssertTrue` method). Add Jakarta constraints for required fields.
2. Create `BookingService` (with `@Transactional`):
   - `createBooking(request)` → find equipment (throw if not found), validate: equipment.status must not be MAINTENANCE/RETIRED (§3.1 rule 1: cannot request equipment not eligible). Create Booking with status PENDING, user from temporary source, startAt/endAt (validate startAt < endAt, §3.1 rule 8), requestNote.
   - `getMyBookings(...)` → list bookings for a given userId (temporary parameter), paginated.
3. Create `BookingController`:
   - `POST /api/v1/bookings` with body; uses temporary user identification: for now, read `userId` from a header like `X-Dev-User-Id` or from a request param? Choose the simplest: a request param `userId` on the POST, and for the list, `?userId=...`. Add a clear comment `// TEMPORARY: user identity comes from the client; replaced by the SecurityContext in Phase 4. This is NOT authorization.
4. Test via curl:
   - Create a user (need a user — you can insert one via psql or use existing users table; for simplicity, insert a test user via psql in the check step).
   - Create equipment (from 3.5/3.6).
   - POST booking for equipment, with startAt in future, endAt later. Expect 201 (or 200) with booking status PENDING.
   - POST booking with startAt after endAt → 400 (validation error).
   - POST booking for maintenance equipment → 400 (business rule).
   - GET bookings for that user → shows the booking with status PENDING.
5. Commit: `feat: Booking creation + retrieval (temporary dev-only user resolution)`

**WARNING:** Do not implement any authorization in this sub-phase. Do not check that the user in the request is the same as the authenticated user. Phase 4 will replace the temporary userId with the security context.

**Learn / notes:** record this as "temporary" in `PROJECT-STATUS.md`.

---

## Sub-phase 3.8 — SQL inspection: N+1 and fetch joins

**Goal:** Observe the actual SQL Hibernate generates for the key queries, identify N+1 problems, and verify fetch join usage.

**Do:**
1. The configuration already has `spring.jpa.show-sql=true` and `spring.jpa.properties.hibernate.format_sql=true`. Run the app and make requests (e.g., GET /api/v1/equipment with several items, GET /api/v1/bookings with several).
2. Watch the console/log for SQL statements. For example:
   - For `GET /api/v1/equipment` (list) without fetch join: you'll see a query for equipments, then N additional queries for each lab (one per row) → N+1.
   - For `GET /api/v1/equipment/{id}` using `findByIdFetchJoin`: you should see a single query with a JOIN to labs.
3. Adjust: ensure the equipment list endpoint uses the fetch join repository method (from 3.3/3.6) or configure an entity graph to avoid N+1. Demonstrate: list equipment with labName should issue 1 query (if using fetch join method) or N+1 if not.
4. Document findings in `PROJECT-STATUS.md`: for the list endpoint, note that using `findByLabFetchJoin` (or `fetch join` in a custom query) avoided N+1; without it, you'd get N+1 (one query per lab). Recommend always fetching what you map in the DTO (here: lab name).

**Check:** You can read the SQL log and identify (a) a JOIN query for equipment+lab, (b) the count query for pagination (`count(*)`), (c) an N+1 example for another query.

**Learn / interview notes:**
- *"N+1 problem"* — querying N parent rows, then N separate queries for each child's association. Fix: fetch join, entity graph, or batch loading (`@BatchSize`).
- *"Fetch join"* — `left join fetch e.lab` fetches lab in the same query, avoiding N+1.
- *"Pagination adds a count query"* — `Page` requires `count(*)` to compute totalElements; `Slice` doesn't. Good to know.

---

## Sub-phase 3.9 — Optimistic locking on Booking

**Goal:** Add `@Version` to `Booking` (already done in 3.1) and demonstrate that concurrent updates to the same Booking cause a `OptimisticLockException` / retry needed, proving the version column enforces safety.

**Do:**
1. The `version` column and `@Version Long version` field are already in the Booking entity and schema (V1). Verify schema has `version BIGINT NOT NULL DEFAULT 0`.
2. Write a test (JUnit, no Spring context, using plain Mockito? or use `@DataJpaTest` with the real DB?) — simplest: a small unit test that instantiates a Booking, sets version, modifies a field, and checks Hibernate's behavior is not directly testable without DB. Better: write an integration test using `@SpringBootTest` with the real PostgreSQL (since you have it running). Test:
   - Load a booking, change its requestNote, save via repository → version increments.
   - Load the same booking twice in two transactions (or use two EntityManager instances), update the same row with different version → one succeeds, the other throws `OptimisticLockFailureException`.
   This is complex; a simpler demonstration: manually update the version column in psql to a wrong value and try to save via repository → exception. Or just document the mechanism and add a comment. I'll suggest a pragmatic approach:
   - Add a test that uses `@DataJpaTest` (which will use the real PostgreSQL if configured; but `@DataJpaTest` by default replaces the DataSource with an embedded one unless configured; with `@AutoConfigureTestDatabase(replace = Replace.NONE)` it uses the configured PostgreSQL). This is getting heavy for Phase 3.
   Better: Do a manual demonstration: 
   a. Create a booking via API or psql.
   b. In psql, set `version = version - 1` for that row (simulate stale version).
   c. Use the repository in a small test (or via a temporary service method) to update the booking (e.g., change status to APPROVED via a service method).
   d. Observe `OptimisticLockFailureException` in the logs, proving the version constraint caught the concurrent modification.
3. Alternatively, simply note in `PROJECT-STATUS.md` that `@Version` + `version` column provide optimistic locking, explain how it works (Hibernate increments version on update; if the row was modified in the meantime, the update fails with `OptimisticLockFailureException` → application should catch and retry or fail with 409). Add a comment on the Booking entity.
4. Commit: `feat: optimistic locking on Booking (@Version)` (with documentation).

Given the complexity, I'll simplify: in the detailed plan, I'll instruct to add a short integration test class `BookingOptimisticLockTest` using `@SpringBootTest` + `@Autowired BookingRepository` that:
- saves a booking
- clears the persistence context? Actually simplest deterministic test: use `TestEntityManager`? I'll write a test that:
```java
@SpringBootTest
class BookingOptimisticLockTest {
    @Autowired BookingRepository bookingRepository;
    @Autowired TestEntityManager em; // from spring-boot-test
    @Test
    void optimisticLockDetectsStaleVersion() {
        Booking b = new Booking(); ... set fields ...
        Booking saved = bookingRepository.save(b); // version = 0
        em.clear();
        Booking loaded = bookingRepository.findById(saved.getId()).orElseThrow();
        loaded.setRequestNote("changed"); // dirty
        try {
            bookingRepository.saveAndFlush(loaded); // or saveAndFlush
            // this should throw OptimisticLockFailureException if version changed on DB
        } catch (OptimisticLockFailureException e) { ... }
    }
}
```
Hmm, to simulate stale version, you'd need to change the version in DB externally. The cleanest deterministic test: use two EntityManagers or a native query to set version wrong. I'll simplify: the test will show that updating the same entity within the same persistence context doesn't increment version (because it's the same instance), so version change detection requires a fresh load. I'll present the manual psql approach as the demonstration and leave the automated test as a stretch. The plan should be actionable; I'll say: "For the demonstration, manually corrupt the version via psql and then attempt an update via a service method; observe the exception. Record it."

OK, to keep the plan actionable without overcomplicating, I'll write: Sub-phase 3.9 — "Add a version bump on update: verify that modifying a booking (e.g., via a service method that sets status) increments the version column, and that setting the version back manually in psql causes an OptimisticLockFailureException when saving." Provide psql commands.

---

## Sub-phase 3.10 — Consolidation, tests, and documentation

**Goal:** End Phase 3 with clean code, working vertical slices, and your interview notes.

**Do:**
1. **Final structure audit.** Expected packages/files:
   ```
   src/main/java/com/labvault/api/
   ├── domain/          (User, Lab, Equipment, Booking, enums)
   ├── persistence/    (repositories: UserRepository, LabRepository, EquipmentRepository, BookingRepository)
   ├── service/        (LabService, EquipmentService, BookingService, mappers)
   ├── controller/     (HealthController, LabController, EquipmentController, BookingController)
   ├── dto/            (existing DTOs + LabDto, EquipmentDto, BookingDto)
   └── exception/      (ResourceNotFoundException, GlobalExceptionHandler from Phase 2)
   src/main/resources/
   ├── application.properties
   └── db/migration/V1__initial_schema.sql
   ```
   Delete scratch files.
2. **Run full verification:** `.\mvnw.cmd clean test` → green. `.\mvnw.cmd spring-boot:run` → app starts (with Flyway migrations applied), all vertical slices respond via curl (labs, equipment, bookings).
3. **Write `PROJECT-STATUS.md`** (create or update) with: current phase (3), decisions made (entity mappings, no cascade, LAZY fetch, Instant time, @Version on Booking, Flyway, ddl-auto=none, dev-only booking user resolution), tests run + results, known issues (e.g., "booking user resolution is temporary"), next task = Phase 4 detailed plan.
4. **Write Chapter 3 interview notes** (in `PROJECT-STATUS.md` or a separate section): in your own words, answer: ORM vs JPA vs Hibernate; entity vs DTO; persistence context/first-level cache; lazy vs eager; N+1; derived queries vs custom JPQL; `@Transactional` semantics; dirty checking; cascade; DB constraints as integrity boundary; version/optimistic locking; how to inspect SQL.
5. Tag: `git tag phase-3-complete` after the final commit.

**Exit criteria (checklist):**
- [ ] Four entities persist in PostgreSQL via Flyway migration; no Hibernate DDL (`ddl-auto=none`).
- [ ] Relationships (Lab↔Equipment, User↔Booking, Equipment↔Booking) mapped with owning sides, LAZY fetch, no cascade.
- [ ] Repositories with derived queries, custom `@Query` (fetch join), and pagination work.
- [ ] DTO ↔ entity mapping in services; controllers thin; entities not serialized.
- [ ] Vertical slices: Lab create/list/get; Equipment create/list/get; Booking create/list (temporary user resolution).
- [ ] N+1 avoided via fetch join for equipment detail; SQL inspection done for key queries.
- [ ] `clean test` green; app starts; all endpoints return expected status codes.
- [ ] `PROJECT-STATUS.md` updated with decisions; Chapter 3 interview notes written.

**Bring back to me:** (1) final package tree, (2) `clean test` result line, (3) your one-sentence explanation of owning side vs owning side for one relationship (e.g., `Equipment.lab` owns `lab_id`), (4) the N+1 fix you applied (fetch join), (5) any deviation + reason, (6) any error text verbatim.

---

## Troubleshooting (Phase 3 common failures, in order of likelihood)

| Symptom | Likely cause | Fix / investigate |
|---|---|---|
| `Failed to configure a DataSource: 'url' attribute is not specified` | Missing/wrong datasource properties | Check `application.properties` for `spring.datasource.url`; run with `--debug` to see effective properties. |
| `FlywayException: Unable to resolve schema location` | `spring.flyway.locations` wrong or `db/migration` folder missing | Ensure folder is `src/main/resources/db/migration` and file is `V1__initial_schema.sql`; check `classpath:db/migration`. |
| `org.hibernate.AnnotationException: No default constructor` | Entity class lacks a no-arg constructor (JPA requires it) | Add a no-arg constructor to each entity (private no-arg for Hibernate? No, protected/package-private no-arg is typical; just add `public User() {}`). |
| `org.hibernate.MappingException: could not determine type for: java.time.Instant` (older Hibernate) | Hibernate version too old; Spring Boot 4.2 ships Hibernate 7.x which supports Instant natively | If you see this, check Hibernate version in dependency tree; upgrade Spring Boot. Hibernate 6+ supports Instant as TIMESTAMP. |
| `org.hibernate.ConstraintViolationException` on insert | Column mismatch (e.g., `created_at` null because @PrePersist didn't fire) | Check `@PrePersist` callbacks exist on entities; or DB column names don't match mapped column names (Hibernate naming strategy: camelCase → snake_case). Use `@Column(name="created_at")` as set. |
| Derived query method name doesn't match | Method name parse error (e.g., missing `By`, wrong keyword) | Read the startup log for the exact parse error; fix method name. Common: `findByLabId` is valid; `findLabId` is not. |
| `Page` serialization shows `totalElements: 0` but you have rows | Repository method returning `Slice` not `Page`, or filter mismatch | Ensure the method returns `Page` or `Slice`; check the service maps correctly. |
| N+1 observed despite `fetch join` | The fetch join wasn't used (maybe the wrong repository method called) | Check the repository method name; add `left join fetch` in the `@Query`. |
| `OptimisticLockFailureException` on booking update | Version mismatch (stale version) — actually this is the *expected* behavior demonstrating the feature. | This is a good sign; the mechanism works. To test correctly, set version wrong via psql. |
| `Cannot create pool` / connection refused | PostgreSQL not running or wrong port/credentials | Check `docker ps`, or `psql -h localhost -p 5432 -U labvault -d labvault -c "select 1"`. |

---

## Explicitly NOT in Phase 3

- Security (Phase 4): no authentication, no role checks, no ownership checks.
- Booking state transitions (approve/reject/cancel) — Phase 5.
- Overlapping booking prevention (Phase 6).
- Docker Compose for PostgreSQL (Phase 7).
- Testcontainers (Phase 9).
- API version / pagination beyond what Phase 2 established.
- Lombok, MapStruct, QueryDSL, etc.
