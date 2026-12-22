package com.interwallets.transfer.infrastructure;

import com.interwallets.common.security.ReferenceKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
class ReferenceConfiguration {
    @Bean
    ReferenceKey referenceKey(@Value("${TRANSFER_REFERENCE_KEY:}") String value) {
        return new ReferenceKey(value);
    }

    @Bean
    SmartInitializingSingleton verifyReferenceKey(ReferenceKey key, JdbcTemplate jdbc) {
        return () -> key.verify("transfer", jdbc.queryForObject("SELECT marker FROM reference_key_check", byte[].class));
    }
}
