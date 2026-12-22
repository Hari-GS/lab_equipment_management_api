package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.Lab;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LabRepository extends JpaRepository<Lab, Long> {

    Page<Lab> findByNameContainingIgnoreCase(String name, Pageable pageable);

    Page<Lab> findByBuilding(String building, Pageable pageable);

    List<Lab> findByBuilding(String building);
}