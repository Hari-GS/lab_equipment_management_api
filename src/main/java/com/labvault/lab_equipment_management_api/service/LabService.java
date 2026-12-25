package com.labvault.lab_equipment_management_api.service;

import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import com.labvault.lab_equipment_management_api.domain.Lab;
import com.labvault.lab_equipment_management_api.dto.request.CreateLabRequest;
import com.labvault.lab_equipment_management_api.dto.response.LabResponse;
import com.labvault.lab_equipment_management_api.exception.ResourceNotFoundException;
import com.labvault.lab_equipment_management_api.mapper.LabMapper;
import com.labvault.lab_equipment_management_api.repository.LabRepository;

import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LabService {

    private final LabRepository labRepository;

    public LabService(LabRepository labRepository) {
        this.labRepository = labRepository;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public LabResponse create(CreateLabRequest request) {
        Lab lab = new Lab(
                request.name(),
                request.building(),
                request.description());

        Lab saved = labRepository.save(lab);
        return LabMapper.toResponse(saved);
    }

    public Page<LabResponse> getList(Pageable pageable) {
        return labRepository.findAll(pageable)
                .map(LabMapper::toResponse);
    }

    public LabResponse getById(Long id) {
        Lab lab = labRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lab not found: " + id));

        return LabMapper.toResponse(lab);
    }
}