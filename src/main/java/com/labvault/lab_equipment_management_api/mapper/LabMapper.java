package com.labvault.lab_equipment_management_api.mapper;

import com.labvault.lab_equipment_management_api.domain.Lab;
import com.labvault.lab_equipment_management_api.dto.response.LabResponse;

public final class LabMapper {

    private LabMapper() {
    }

    public static LabResponse toResponse(Lab lab) {
        return new LabResponse(
                lab.getId(),
                lab.getName(),
                lab.getBuilding(),
                lab.getDescription(),
                lab.getCreatedAt(),
                lab.getUpdatedAt());
    }
}