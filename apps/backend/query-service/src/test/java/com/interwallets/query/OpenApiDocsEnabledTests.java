package com.interwallets.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** M-01 DAST: with the switch on (deploy/scripts/compose-tests/compose.dast.yml) the spec exists, but only with a valid JWT. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "springdoc.api-docs.enabled=true"})
@Import(OpenApiDocsTestSupport.JwtTestConfig.class)
class OpenApiDocsEnabledTests extends OpenApiDocsTestSupport {

    @Test
    void servesTheSpecWithAValidJwt() throws Exception {
        HttpResponse<String> response = get(API_DOCS, token());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"openapi\""), "springdoc answers an OpenAPI document");
        assertTrue(response.body().contains("/api/queries/"), "the spec lists the query API that ZAP scans");
    }

    @Test
    void stillRequiresAJwt() throws Exception {
        assertEquals(401, get(API_DOCS, null).statusCode());
    }
}
