package com.labvault.lab_equipment_management_api.config;

public class BannerFormatter {

    private final String prefix;

    public BannerFormatter(String prefix) {
        this.prefix = prefix;
    }

    public String format(String message) {
        return prefix + message;
    }
}