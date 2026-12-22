package com.labvault.lab_equipment_management_api.controller;

import com.labvault.lab_equipment_management_api.dto.request.CreateLabRequest;
import com.labvault.lab_equipment_management_api.dto.response.LabResponse;
import com.labvault.lab_equipment_management_api.service.LabService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/labs")
public class LabController {

    private final LabService labService;

    public LabController(LabService labService) {
        this.labService = labService;
    }

    @PostMapping
    public ResponseEntity<LabResponse> createLab(
            @Valid @RequestBody CreateLabRequest request) {

        LabResponse created = labService.create(request);
        URI location = URI.create("/api/v1/labs/" + created.id());

        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    public Page<LabResponse> listLabs(
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {

        return labService.getList(pageable);
    }

    @GetMapping("/{id}")
    public LabResponse getLab(@PathVariable Long id) {
        return labService.getById(id);
    }
}