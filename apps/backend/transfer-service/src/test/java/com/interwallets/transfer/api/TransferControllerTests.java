package com.interwallets.transfer.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interwallets.common.security.ServletSecurityAutoConfiguration;
import com.interwallets.transfer.infrastructure.mock.MockTransferStore;
import jakarta.servlet.Filter;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringJUnitWebConfig(TransferControllerTests.MvcConfig.class)
@TestPropertySource(properties = "app.security.audience=interwallets-api")
class TransferControllerTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PATH = "/api/transfers";
    private static final String READ = "Bearer reader";
    private static final String WRITE = "Bearer writer";
    private static final String DRAFT = """
            {"account":"sauce-main","destination":"ceibo-main","cents":1000}
            """;

    private MockMvc mvc;

    @BeforeEach
    void setUp(WebApplicationContext context) {
        mvc = securedMvc(context);
    }

    static MockMvc securedMvc(WebApplicationContext context) {
        Filter security = context.getBean("springSecurityFilterChain", Filter.class);
        return MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    @Test
    void requiresAuthenticationAndChecksEachScopeIndependently() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(post(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(post(PATH + "/any/check")).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", WRITE)).andExpect(status().isForbidden());
        mvc.perform(post(PATH).header("Authorization", READ)).andExpect(status().isForbidden());
        mvc.perform(post(PATH + "/any/check").header("Authorization", READ)).andExpect(status().isForbidden());
    }

    @Test
    void checkResolvesSeededPendingOrderOnlyForItsOwner() throws Exception {
        String snapshot = mvc.perform(get(PATH).header("Authorization", READ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balances.junco-savings").value(1000000))
                .andExpect(jsonPath("$.history[0].status").value("pending"))
                .andReturn().getResponse().getContentAsString();
        String id = JSON.readTree(snapshot).at("/history/0/id").asString();

        mvc.perform(post(PATH + "/{id}/check", id).header("Authorization", "Bearer verifier"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfer.id").value(id))
                .andExpect(jsonPath("$.transfer.status").value("completed"))
                .andExpect(jsonPath("$.snapshot.balances.junco-savings").value(2250000));
    }

    @Test
    void replayReturnsSameResultAndOtherUsersCannotCheckTheOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        String result = mvc.perform(send(DRAFT, key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfer.status").value("completed"))
                .andExpect(jsonPath("$.transfer.rejection").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.transfer.cents").value(1000))
                .andExpect(jsonPath("$.snapshot.balances.sauce-main").value(5839000))
                .andReturn().getResponse().getContentAsString();

        String replay = mvc.perform(send(DRAFT, key)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(result, replay);

        String id = JSON.readTree(result).at("/transfer/id").asString();
        mvc.perform(post(PATH + "/{id}/check", id).header("Authorization", "Bearer verifier"))
                .andExpect(status().isNotFound());
    }

    @Test
    void insufficientFundsAreABusinessRejection() throws Exception {
        mvc.perform(send(DRAFT.replace("1000", "99999999"), UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfer.status").value("rejected"))
                .andExpect(jsonPath("$.transfer.rejection").value("balance"));
    }

    @Test
    void requiresUuidHeader() throws Exception {
        mvc.perform(post(PATH).header("Authorization", WRITE).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isBadRequest());
        mvc.perform(send(DRAFT, "-".repeat(36))).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{}",
            "{\"account\":\"sauce-main\",\"destination\":\"ceibo-main\",\"cents\":0}",
            "{\"account\":\"sauce-main\",\"destination\":\"sauce-main\",\"cents\":1}",
            "{\"account\":\"unknown\",\"destination\":\"ceibo-main\",\"cents\":1}"
    })
    void rejectsInvalidDrafts(String draft) throws Exception {
        mvc.perform(send(draft, UUID.randomUUID().toString())).andExpect(status().isBadRequest());
    }

    private MockHttpServletRequestBuilder send(String body, String key) {
        return post(PATH)
                .header("Authorization", WRITE)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    @TestConfiguration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({ServletSecurityAutoConfiguration.class, TransferController.class, MockTransferStore.class})
    static class MvcConfig {

        // Keep the shared security chain and scope conversion. Only token decoding is local.
        @Bean
        @Primary
        JwtDecoder testDecoder() {
            return token -> Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject(token.equals("writer") ? "sender" : "owner")
                    .claim("scope", token.equals("reader") ? "accounts:read" : "transfers:write")
                    .build();
        }
    }
}
