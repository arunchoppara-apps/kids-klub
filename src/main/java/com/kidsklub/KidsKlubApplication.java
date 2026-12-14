package com.kidsklub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(scanBasePackages = {"com.kidsklub", "com.admintheme.nimbus"})
@ConfigurationPropertiesScan
public class KidsKlubApplication {

    public static void main(String[] args) {
        SpringApplication.run(KidsKlubApplication.class, args);
    }
}