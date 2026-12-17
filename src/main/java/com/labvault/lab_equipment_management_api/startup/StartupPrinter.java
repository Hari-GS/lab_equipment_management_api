package com.labvault.lab_equipment_management_api.startup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.labvault.lab_equipment_management_api.config.BannerFormatter;

@Component
public class StartupPrinter implements ApplicationRunner {

    private final BannerFormatter bannerFormatter;

    public StartupPrinter(BannerFormatter bannerFormatter) {
        this.bannerFormatter = bannerFormatter;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println(
                bannerFormatter.format(""));
    }
}
