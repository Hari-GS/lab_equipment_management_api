package com.labvault.lab_equipment_management_api.dto.request;

import java.time.Instant;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBookingRequest(
                @NotNull Long equipmentId,
                @NotNull Instant startAt,
                @NotNull Instant endAt,
                @Size(max = 1000) String requestNote) {
}