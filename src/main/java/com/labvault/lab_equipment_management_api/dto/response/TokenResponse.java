package com.labvault.lab_equipment_management_api.dto.response;

import java.time.Instant;

public record TokenResponse(
        String tokenType,
        String accessToken,
        Instant expiresAt) {
}