package com.labvault.lab_equipment_management_api.controller;

import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.labvault.lab_equipment_management_api.dto.response.EquipmentSummaryResponse;

@RestController
@RequestMapping("/api/v1/labs")
public class LabController {

    @GetMapping
    public Page<EquipmentSummaryResponse> listLabs(
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {

        return Page.empty(pageable);
    }

}