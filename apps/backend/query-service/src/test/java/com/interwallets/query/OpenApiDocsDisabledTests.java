package com.interwallets.query;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** M-01 DAST: by default (production) springdoc is off and the spec does not exist, even with a JWT. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@Import(OpenApiDocsTestSupport.JwtTestConfig.class)
class OpenApiDocsDisabledTests extends OpenApiDocsTestSupport {

    @Test
    void specIsNotServedByDefault() throws Exception {
        assertEquals(404, get(API_DOCS, token()).statusCode());
    }
}
