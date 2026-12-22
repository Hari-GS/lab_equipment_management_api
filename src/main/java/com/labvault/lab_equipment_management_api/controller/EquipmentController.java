package com.labvault.lab_equipment_management_api.controller;

import com.labvault.lab_equipment_management_api.dto.request.CreateEquipmentRequest;
import com.labvault.lab_equipment_management_api.dto.response.EquipmentResponse;
import com.labvault.lab_equipment_management_api.service.EquipmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/equipment")
@Validated
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @PostMapping
    public ResponseEntity<EquipmentResponse> create(
            @Valid @RequestBody CreateEquipmentRequest request) {
        EquipmentResponse created = equipmentService.create(request);

        URI location = URI.create("/api/v1/equipment/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public Page<EquipmentResponse> list(
            @RequestParam(required = false) @Positive Long labId,
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return equipmentService.list(labId, pageable);
    }

    @GetMapping("/{id}")
    public EquipmentResponse getById(@PathVariable @Positive Long id) {
        return equipmentService.getById(id);
    }
}