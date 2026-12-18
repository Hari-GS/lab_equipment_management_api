## Sub-phase 3.1 — Domain Entity Design

### Entities

- User
- Lab
- Equipment
- Booking

### Persistence decisions

1. All entities use GenerationType.IDENTITY.
2. Shared createdAt and updatedAt fields are inherited
   from AuditedEntity (@MappedSuperclass).
3. All timestamps use java.time.Instant.
4. Enums are persisted using EnumType.STRING.
5. All entity associations use FetchType.LAZY.
6. No CascadeType.ALL or blanket cascade configuration.
7. Entity collections are initialized using ArrayList.
8. Entities use protected no-argument constructors.
9. Database table names are explicitly defined.
10. Unique constraints:
    - users.email
    - equipment.asset_tag (nullable)
11. Booking uses @Version for optimistic locking.
12. Booking reviewer is represented as a lazy User
    association to maintain referential integrity.

### Relationship ownership

- Equipment.lab owns the lab_id foreign key.
- Booking.user owns the user_id foreign key.
- Booking.equipment owns the equipment_id foreign key.
- Booking.reviewer owns the reviewed_by foreign key.
- Lab.equipment is inverse.
- User.bookings is inverse.
- Equipment.bookings is inverse.

### Schema management

- Flyway owns all database schema changes.
- Hibernate ddl-auto remains none.
- No entity tables created in this sub-phase.

### Timestamp management

- @PrePersist initializes createdAt and updatedAt.
- @PreUpdate refreshes updatedAt.
- Hibernate manages @Version automatically.

### Deliberate design decisions

- No cascade operations by default.
- No direct entity serialization in REST responses.
- DTOs will be used at API boundaries.
- Booking starts with PENDING status.
- Booking end time must be after start time.
