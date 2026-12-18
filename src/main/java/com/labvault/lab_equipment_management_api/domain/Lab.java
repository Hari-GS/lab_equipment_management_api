package com.labvault.lab_equipment_management_api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "labs")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Accessors(chain = false)
public class Lab extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String building;

    @Column(length = 2000)
    private String description;

    @OneToMany(mappedBy = "lab", fetch = FetchType.LAZY)
    private List<Equipment> equipment = new ArrayList<>();

    void addEquipment(Equipment item) {
        this.equipment.add(item);
    }

    public Lab(String name, String building, String description) {
        this.name = name;
        this.building = building;
        this.description = description;
    }
}