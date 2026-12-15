package com.interwallets.integration;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class IntegrationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IntegrationServiceApplication.class, args);
    }

    /** Injected wherever "now" is needed (BP-13): a single, replaceable source of time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
