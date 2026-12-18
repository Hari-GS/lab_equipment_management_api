package com.labvault.lab_equipment_management_api.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "bookings")
public class Booking extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "request_note", length = 2000)
    private String requestNote;

    // Optional administrator who reviewed this booking.
    // LAZY relationship preserves referential integrity.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewer;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Version
    private Long version;

    protected Booking() {
    }

    public Booking(
            User user,
            Equipment equipment,
            Instant startAt,
            Instant endAt,
            String requestNote) {
        this.user = Objects.requireNonNull(user);
        this.equipment = Objects.requireNonNull(equipment);
        this.startAt = Objects.requireNonNull(startAt);
        this.endAt = Objects.requireNonNull(endAt);
        this.requestNote = requestNote;
        this.status = BookingStatus.PENDING;

        if (!endAt.isAfter(startAt)) {
            throw new IllegalArgumentException(
                    "Booking end time must be after start time");
        }

        user.addBooking(this);
        equipment.addBooking(this);
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getRequestNote() {
        return requestNote;
    }

    public User getReviewer() {
        return reviewer;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public Long getVersion() {
        return version;
    }
}
