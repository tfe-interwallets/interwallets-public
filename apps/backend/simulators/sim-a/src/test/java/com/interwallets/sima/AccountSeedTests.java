package com.interwallets.sima;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@Testcontainers(disabledWithoutDocker = true)
class AccountSeedTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Test
    void retainsOriginalCurrenciesOnReset() {
        var reset = new ResourceDatabasePopulator(new ClassPathResource("db/sim-reset.sql"));
        for (int attempt = 0; attempt <= 2; attempt++) {
            if (attempt > 0) {
                reset.execute(dataSource);
            }
            assertThat(jdbc.queryForList("SELECT currency FROM sim_a_account ORDER BY id", String.class))
                    .containsExactly("ARS", "USD", "ARS", "ARS", "ARS");
            assertThat(jdbc.queryForObject("SELECT count(DISTINCT holder_ref) FROM sim_a_account", Integer.class))
                    .isEqualTo(3);
            assertThat(jdbc.queryForObject(
                    "SELECT available_amount * 100 FROM sim_a_balance WHERE account_id = 'A-0003'",
                    Long.class)).isEqualTo(2500000L);
        }
    }
}
