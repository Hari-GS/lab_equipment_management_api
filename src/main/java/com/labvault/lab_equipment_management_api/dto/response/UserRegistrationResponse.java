package com.labvault.lab_equipment_management_api.dto.response;

import com.labvault.lab_equipment_management_api.domain.UserRole;

public record UserRegistrationResponse(
        Long id,
        String fullName,
        String email,
        UserRole role) {
}