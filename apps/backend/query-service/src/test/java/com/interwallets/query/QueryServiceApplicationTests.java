package com.interwallets.query;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * query-service owns no database, so no Testcontainers resource is required for the context test.
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
class QueryServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
