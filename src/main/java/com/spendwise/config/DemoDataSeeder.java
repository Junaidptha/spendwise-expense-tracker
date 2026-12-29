package com.spendwise.config;

import com.spendwise.service.DemoDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Runs once at startup, but only when SEED_DEMO_DATA=true (app.seed-demo-data=true). */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final DemoDataService demoDataService;

    public DemoDataSeeder(DemoDataService demoDataService) {
        this.demoDataService = demoDataService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (demoDataService.seed()) {
            log.info("Demo data created. Login: {} / {}", DemoDataService.DEMO_EMAIL, DemoDataService.DEMO_PASSWORD);
        } else {
            log.info("Demo user already exists, nothing to seed");
        }
    }
}
