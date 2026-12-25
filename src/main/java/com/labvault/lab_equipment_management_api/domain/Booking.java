package com.labvault.lab_equipment_management_api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "bookings")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Accessors(chain = false)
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

    public void approveBy(User reviewer) {
        if (user.getId().equals(reviewer.getId())) {
            throw new IllegalStateException("An administrator cannot approve their own booking.");
        }

        requirePending();
        this.status = BookingStatus.APPROVED;
        this.reviewer = reviewer;
        this.reviewedAt = Instant.now();
    }

    public void rejectBy(User reviewer) {
        if (user.getId().equals(reviewer.getId())) {
            throw new IllegalStateException("An administrator cannot reject their own booking.");
        }

        requirePending();
        this.status = BookingStatus.REJECTED;
        this.reviewer = reviewer;
        this.reviewedAt = Instant.now();
    }

    public void cancelByOwner(Long actingUserId) {
        if (!user.getId().equals(actingUserId)) {
            throw new IllegalStateException("Only the booking owner can cancel this booking.");
        }

        requirePending();
        this.status = BookingStatus.CANCELLED;
    }

    private void requirePending() {
        if (status != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending bookings can change state.");
        }
    }
}