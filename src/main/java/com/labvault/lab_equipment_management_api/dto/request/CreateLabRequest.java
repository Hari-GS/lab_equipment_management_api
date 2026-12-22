package com.labvault.lab_equipment_management_api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLabRequest(

                @NotBlank(message = "Lab name must not be blank") @Size(max = 100, message = "Lab name must be at most 100 characters") String name,

                @NotBlank(message = "Building must not be blank") @Size(max = 100, message = "Building must be at most 50 characters") String building,

                @Size(max = 2000, message = "Description must be at most 2000 characters") String description

) {
}