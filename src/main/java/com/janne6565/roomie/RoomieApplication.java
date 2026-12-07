package com.janne6565.roomie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

// Authentication is the app's own JWT filter; without the exclusion Boot creates an in-memory
// user and prints its generated password into the logs on every start.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@EnableScheduling
public class RoomieApplication {

    public static void main(String[] args) {
        SpringApplication.run(RoomieApplication.class, args);
    }
}
