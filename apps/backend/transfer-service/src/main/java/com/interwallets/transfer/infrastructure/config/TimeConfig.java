package com.interwallets.transfer.infrastructure.config;

import com.interwallets.transfer.application.VerificationPolicy;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VerificationPolicy.class)
class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
