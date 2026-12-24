package com.labvault.lab_equipment_management_api.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.labvault.lab_equipment_management_api.domain.User;
import com.labvault.lab_equipment_management_api.domain.UserRole;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByRole(UserRole role);
}