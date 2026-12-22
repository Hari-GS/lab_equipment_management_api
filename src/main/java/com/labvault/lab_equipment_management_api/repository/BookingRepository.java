package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.Booking;
import com.labvault.lab_equipment_management_api.domain.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Page<Booking> findByUserId(Long userId, Pageable pageable);

    List<Booking> findByUserIdAndStatus(Long userId, BookingStatus status);

    @Query("select b from Booking b where b.equipment.id = :equipmentId and b.status in :statuses")
    List<Booking> findByEquipmentIdAndStatusIn(
            @Param("equipmentId") Long equipmentId,
            @Param("statuses") Collection<BookingStatus> statuses);
}