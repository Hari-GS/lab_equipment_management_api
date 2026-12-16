package com.labvault.lab_equipment_management_api.startup;

import org.springframework.stereotype.Service;

@Service
public class GreetingService {
    public String getGreeting() {
        return "LabVault API - Phase 1 startup OK";
    }
}
