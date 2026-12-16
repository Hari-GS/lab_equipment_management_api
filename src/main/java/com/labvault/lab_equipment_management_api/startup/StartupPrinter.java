package com.labvault.lab_equipment_management_api.startup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupPrinter implements ApplicationRunner {

    private final GreetingService greetingService;

    public StartupPrinter(GreetingService greetingService) {
        this.greetingService = greetingService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println(greetingService.getGreeting());
    }
}
