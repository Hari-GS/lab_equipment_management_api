package com.labvault.lab_equipment_management_api.dto.request;

import jakarta.validation.constraints.Size;

public record BookingDecisionRequest(
        @Size(max = 1000) String note) {
}