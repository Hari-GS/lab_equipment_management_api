package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.Lab;
import com.labvault.lab_equipment_management_api.repository.LabRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Example;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LabRepositoryQueryByExampleTest {

    @Autowired
    private LabRepository labRepository;

    @Test
    void queryByExampleFindsMatchingLabs() {
        Lab lab = new Lab("Chemistry Lab", "Building A", "Analytical chemistry");
        labRepository.save(lab);

        Lab probe = new Lab("Chemistry Lab", "Building A", "Analytical chemistry");

        Example<Lab> example = Example.of(probe);
        assertThat(labRepository.findAll(example)).hasSize(1);
        assertThat(labRepository.findAll(example).isEmpty()).isFalse();
    }
}