package com.labvault.lab_equipment_management_api.startup;

import com.labvault.lab_equipment_management_api.config.AppProperties;
import org.springframework.stereotype.Service;

@Service
public class GreetingService {

    private final AppProperties appProperties;

    public GreetingService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String getGreeting() {
        return appProperties.name() + " API v" + appProperties.version();
    }
}