package com.labvault.lab_equipment_management_api.service;

import com.labvault.lab_equipment_management_api.domain.Equipment;
import com.labvault.lab_equipment_management_api.domain.EquipmentStatus;
import com.labvault.lab_equipment_management_api.domain.Lab;
import com.labvault.lab_equipment_management_api.dto.request.CreateEquipmentRequest;
import com.labvault.lab_equipment_management_api.dto.response.EquipmentResponse;
import com.labvault.lab_equipment_management_api.exception.ResourceNotFoundException;
import com.labvault.lab_equipment_management_api.mapper.EquipmentMapper;
import com.labvault.lab_equipment_management_api.repository.EquipmentRepository;
import com.labvault.lab_equipment_management_api.repository.LabRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final LabRepository labRepository;

    public EquipmentService(
            EquipmentRepository equipmentRepository,
            LabRepository labRepository) {
        this.equipmentRepository = equipmentRepository;
        this.labRepository = labRepository;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public EquipmentResponse create(CreateEquipmentRequest request) {
        Lab lab = labRepository.findById(request.labId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lab not found: " + request.labId()));

        Equipment equipment = new Equipment(
                lab,
                request.name(),
                request.description(),
                request.assetTag(),
                EquipmentStatus.AVAILABLE);

        Equipment saved = equipmentRepository.save(equipment);
        return EquipmentMapper.toResponse(saved);
    }

    public Page<EquipmentResponse> list(Long labId, Pageable pageable) {

        Page<Equipment> equipmentPage;

        if (labId == null) {
            equipmentPage = equipmentRepository.findAll(pageable);
        } else {
            equipmentPage = equipmentRepository.findByLabId(labId, pageable);
        }

        return equipmentPage.map(EquipmentMapper::toResponse);
    }

    public EquipmentResponse getById(Long id) {
        Equipment equipment = equipmentRepository.findWithLabById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Equipment not found: " + id));

        return EquipmentMapper.toResponse(equipment);
    }
}