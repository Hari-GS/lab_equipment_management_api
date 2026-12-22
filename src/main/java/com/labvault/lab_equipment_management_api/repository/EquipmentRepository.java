package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.Equipment;
import com.labvault.lab_equipment_management_api.domain.EquipmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EquipmentRepository
        extends JpaRepository<Equipment, Long> {

    // Single equipment with its associated lab
    @EntityGraph(attributePaths = "lab")
    Optional<Equipment> findWithLabById(Long id);

    // All equipment belonging to a particular lab
    @EntityGraph(attributePaths = "lab")
    Page<Equipment> findByLabId(Long labId, Pageable pageable);

    // Paginated equipment with associated lab
    @EntityGraph(attributePaths = "lab")
    Page<Equipment> findAll(Pageable pageable);

    // Equipment filtered by status
    List<Equipment> findByStatus(EquipmentStatus status);
}