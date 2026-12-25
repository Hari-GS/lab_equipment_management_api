package com.labvault.lab_equipment_management_api.service;

import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.labvault.lab_equipment_management_api.dto.request.LoginRequest;
import com.labvault.lab_equipment_management_api.dto.response.TokenResponse;
import com.labvault.lab_equipment_management_api.security.domain.UserPrincipal;
import com.labvault.lab_equipment_management_api.security.jwt.JwtTokenService;

@Service
public class LoginService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;

    public LoginService(
            AuthenticationManager authenticationManager,
            JwtTokenService jwtTokenService) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
    }

    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        email,
                        request.password()));

        if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AuthenticationServiceException(
                    "Unexpected authenticated principal type.");
        }

        JwtTokenService.IssuedToken token = jwtTokenService.issue(principal);

        return new TokenResponse("Bearer", token.value(), token.expiresAt());
    }

    public static class AuthenticationServiceException extends RuntimeException {
        public AuthenticationServiceException(String message) {
            super(message);
        }
    }
}