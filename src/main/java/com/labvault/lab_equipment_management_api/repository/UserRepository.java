package com.labvault.lab_equipment_management_api.repository;

import com.labvault.lab_equipment_management_api.domain.User;
import com.labvault.lab_equipment_management_api.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByRole(UserRole role);
}