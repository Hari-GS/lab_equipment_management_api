package com.labvault.lab_equipment_management_api.dto.response;

import com.labvault.lab_equipment_management_api.domain.BookingStatus;
import java.time.Instant;

public record BookingResponse(
        Long id,
        Long userId,
        Long equipmentId,
        Instant startAt,
        Instant endAt,
        BookingStatus status,
        String requestNote,
        Instant createdAt) {
}