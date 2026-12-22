package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.Equipment;
import com.labvault.lab_equipment_management_api.domain.EquipmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    Page<Equipment> findByLabId(Long labId, Pageable pageable);

    Page<Equipment> findByLabIdAndStatus(Long labId, EquipmentStatus status, Pageable pageable);

    @Query("select e from Equipment e left join fetch e.lab where e.lab.id = :labId")
    Page<Equipment> findByLabFetchJoin(@Param("labId") Long labId, Pageable pageable);

    List<Equipment> findByStatus(EquipmentStatus status);
}