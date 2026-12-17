package com.labvault.lab_equipment_management_api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.labvault.lab_equipment_management_api.startup.GreetingService;

import org.springframework.boot.context.properties.EnableConfigurationProperties;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class StartupConfig {
    @Bean
    public BannerFormatter bannerFormatter(GreetingService greetingService) {
        return new BannerFormatter("[LABVAULT] " + greetingService.getGreeting());
    }
}