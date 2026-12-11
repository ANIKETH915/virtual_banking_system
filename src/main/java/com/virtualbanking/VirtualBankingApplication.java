package com.virtualbanking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.virtualbanking.config.ProductionConfigurationGuard;

@SpringBootApplication
public class VirtualBankingApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(VirtualBankingApplication.class);
        app.addListeners(new ProductionConfigurationGuard());
        app.run(args);
    }
}
