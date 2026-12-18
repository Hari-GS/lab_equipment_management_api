package com.labvault.lab_equipment_management_api.domain;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "equipment", uniqueConstraints = {
        @UniqueConstraint(name = "uk_equipment_asset_tag", columnNames = "asset_tag")
})
public class Equipment extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lab_id", nullable = false)
    private Lab lab;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(name = "asset_tag", length = 50)
    private String assetTag;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentStatus status;

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<Booking> bookings = new ArrayList<>();

    protected Equipment() {
    }

    public Equipment(
            Lab lab,
            String name,
            String description,
            String assetTag,
            EquipmentStatus status) {
        this.lab = Objects.requireNonNull(lab);
        this.name = name;
        this.description = description;
        this.assetTag = assetTag;
        this.status = Objects.requireNonNull(status);

        lab.addEquipment(this);
    }

    public Long getId() {
        return id;
    }

    public Lab getLab() {
        return lab;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getAssetTag() {
        return assetTag;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public List<Booking> getBookings() {
        return bookings;
    }

    void addBooking(Booking booking) {
        this.bookings.add(booking);
    }
}
