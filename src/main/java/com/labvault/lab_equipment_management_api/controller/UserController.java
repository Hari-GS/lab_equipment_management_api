package com.labvault.lab_equipment_management_api.controller;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.labvault.lab_equipment_management_api.dto.request.RegisterRequest;
import com.labvault.lab_equipment_management_api.dto.response.UserRegistrationResponse;
import com.labvault.lab_equipment_management_api.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping
    public ResponseEntity<UserRegistrationResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        UserRegistrationResponse response = authService.register(request);
        URI location = URI.create("/api/v1/users/" + response.id());

        return ResponseEntity.created(location).body(response);
    }
}