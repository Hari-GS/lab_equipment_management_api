package com.labvault.lab_equipment_management_api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "labvault.app")
public record AppProperties(String name, String version) {
}