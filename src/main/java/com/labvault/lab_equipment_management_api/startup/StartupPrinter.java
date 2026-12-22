package com.labvault.lab_equipment_management_api.startup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

// import com.labvault.lab_equipment_management_api.config.BannerFormatter;
import com.labvault.lab_equipment_management_api.repository.UserRepository;

@Component
public class StartupPrinter implements ApplicationRunner {

    private final UserRepository userRepository;

    public StartupPrinter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println(
                userRepository.findById(1L));
    }
}
