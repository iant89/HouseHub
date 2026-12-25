package io.househub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HouseHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(HouseHubApplication.class, args);
    }
}
