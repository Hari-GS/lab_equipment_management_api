package com.labvault.lab_equipment_management_api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "equipments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_equipment_asset_tag", columnNames = "asset_tag")
})
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Accessors(chain = false)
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

    void addBooking(Booking booking) {
        this.bookings.add(booking);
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
}