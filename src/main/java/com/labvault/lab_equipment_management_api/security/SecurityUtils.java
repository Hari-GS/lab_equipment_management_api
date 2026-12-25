package com.labvault.lab_equipment_management_api.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.labvault.lab_equipment_management_api.security.domain.UserPrincipal;

@Component
public class SecurityUtils {

    public Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new IllegalStateException("No authenticated local user is available.");
        }

        return principal.getId();
    }
}