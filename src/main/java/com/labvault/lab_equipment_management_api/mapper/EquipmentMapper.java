package com.labvault.lab_equipment_management_api.mapper;

import com.labvault.lab_equipment_management_api.domain.Equipment;
import com.labvault.lab_equipment_management_api.dto.response.EquipmentResponse;

public final class EquipmentMapper {

    private EquipmentMapper() {
    }

    public static EquipmentResponse toResponse(Equipment equipment) {
        return new EquipmentResponse(
                equipment.getId(),
                equipment.getName(),
                equipment.getLab().getName(),
                equipment.getStatus().name(),
                equipment.getCreatedAt(),
                equipment.getUpdatedAt());
    }
}