package com.labvault.lab_equipment_management_api.dto.response;

import java.time.Instant;

public record LabResponse(
        Long id,
        String name,
        String building,
        String description,
        Instant createdAt,
        Instant updatedAt) {
}