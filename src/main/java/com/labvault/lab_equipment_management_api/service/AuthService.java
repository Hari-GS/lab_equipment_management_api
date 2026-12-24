package com.labvault.lab_equipment_management_api.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.labvault.lab_equipment_management_api.domain.User;
import com.labvault.lab_equipment_management_api.domain.UserRole;
import com.labvault.lab_equipment_management_api.dto.request.RegisterRequest;
import com.labvault.lab_equipment_management_api.dto.response.UserRegistrationResponse;
import com.labvault.lab_equipment_management_api.exception.DuplicateEmailException;
import com.labvault.lab_equipment_management_api.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserRegistrationResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String normalizedName = request.fullName().trim();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException();
        }

        User user = new User(
                normalizedName,
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                UserRole.USER);

        try {
            User saved = userRepository.saveAndFlush(user);

            return new UserRegistrationResponse(
                    saved.getId(),
                    saved.getFullName(),
                    saved.getEmail(),
                    saved.getRole());
        } catch (DataIntegrityViolationException exception) {
            // The unique database index handles concurrent registration races.
            throw new DuplicateEmailException();
        }
    }
}