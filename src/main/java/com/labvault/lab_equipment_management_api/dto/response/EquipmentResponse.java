package com.labvault.lab_equipment_management_api.dto.response;

import java.time.Instant;

public record EquipmentResponse(
        Long id,
        String name,
        String labName,
        String status,
        Instant createdAt,
        Instant updatedAt) {
}