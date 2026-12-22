package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.interwallets.transfer.domain.LegType;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import jakarta.servlet.Filter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false",
        "app.transfer.verification.enabled=true",
        "app.transfer.verification.poll-interval=1h"
})
@Testcontainers(disabledWithoutDocker = true)
@Import(WalletSimulator.class)
class PersistentTransferApiTests {
    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.datasource.username", DB::getUsername);
        registry.add("spring.datasource.password", DB::getPassword);
    }

    @MockitoBean Clock clock;
    @MockitoBean JwtDecoder decoder;
    @Autowired WalletSimulator wallet;
    @Autowired TransferIntentService intents;
    @Autowired JdbcTemplate jdbc;

    Instant now = Instant.parse("2026-12-14T12:00:00Z");
    UUID key = UUID.randomUUID();

    @BeforeEach
    void setup() {
        wallet.reset();
        when(clock.instant()).thenAnswer(invocation -> now);
    }

    RegisterTransfer draft(long cents, UUID destination) {
        return new RegisterTransfer(wallet.owner, key, wallet.source, destination, cents, "USD", UUID.randomUUID());
    }

    @Test
    void rejectsAccountSubstitutionAfterReview() {
        var command = draft(100, wallet.destination);
        var intent = intents.review(command);
        assertThat(intent.destinationRef()).hasSize(64).isNotEqualTo(wallet.destination.toString());
        wallet.replaceDestinationReference();
        assertThatThrownBy(() -> intents.confirm(intent.id(), command))
                .isInstanceOf(IdempotencyConflictException.class);
        assertThat(wallet.calls(LegType.DEBIT)).isZero();
    }

    @Test
    void rejectsIncompleteIntentHash() {
        var intent = intents.review(draft(100, wallet.destination));

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE transfer_intent SET request_hash = ? WHERE id = ?", "a".repeat(63), intent.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void reportsSafeReviewFailuresWithoutDispatching(WebApplicationContext context) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
        when(decoder.decode("fresh")).thenReturn(Jwt.withTokenValue("fresh").header("alg", "RS256")
                .subject(wallet.owner).claim("scope", "accounts:read transfers:write")
                .claim("acr", "2").claim("azp", "interwallets-web")
                .claim("otp_verified_at", now.getEpochSecond()).build());

        assertReviewFailure(mvc, wallet.destination, 48001, "insufficient_funds");
        assertReviewFailure(mvc, wallet.link("B", "ARS", "10"), 100, "currency_mismatch");
        assertReviewFailure(mvc, UUID.randomUUID(), 100, "account_unavailable");
        assertReviewFailure(mvc, wallet.aliasOf(wallet.source), 100, "same_account");
        assertThat(wallet.calls(LegType.DEBIT)).isZero();
    }

    private void assertReviewFailure(org.springframework.test.web.servlet.MockMvc mvc, UUID destination,
            long cents, String reason) throws Exception {
        var draft = """
                {"account":"%s","destination":"%s","cents":%d}
                """.formatted(wallet.source, destination, cents);
        mvc.perform(post("/api/transfers/intents").header("Authorization", "Bearer fresh")
                .header("Idempotency-Key", UUID.randomUUID()).contentType("application/json").content(draft))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value(reason));
    }

    @Test
    void rejectsDirectSendWithoutIntent(WebApplicationContext context) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
        var draft = """
                {"account":"%s","destination":"%s","cents":100}
                """.formatted(wallet.source, wallet.destination).trim();
        for (String token : new String[]{"fresh", "stale"}) {
            when(decoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "RS256")
                    .subject(wallet.owner).claim("scope", "accounts:read transfers:write")
                    .claim("acr", "2").claim("azp", "interwallets-web")
                    .claim("otp_verified_at", now.getEpochSecond() - (token.equals("fresh") ? 0 : 300)).build());
        }
        mvc.perform(post("/api/transfers").header("Authorization", "Bearer fresh")
                .header("Idempotency-Key", key).contentType("application/json").content(draft))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/transfers/intents").header("Authorization", "Bearer fresh")
                .header("Idempotency-Key", "invalid").contentType("application/json").content(draft))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/transfers/intents").header("Authorization", "Bearer fresh")
                .header("Idempotency-Key", key).contentType("application/json").content(draft))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.intentId").isNotEmpty());

        var intent = intents.review(draft(100, wallet.destination));
        var body = draft.substring(0, draft.length() - 1) + ",\"intentId\":\"" + intent.id() + "\"}";
        mvc.perform(post("/api/transfers").header("Authorization", "Bearer stale")
                .header("Idempotency-Key", key).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/transfers").header("Authorization", "Bearer fresh")
                    .header("Idempotency-Key", key).contentType("application/json").content(body))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.transfer.currency").value("USD"))
                    .andExpect(jsonPath("$.transfer.status").value("completed"));
        }
        mvc.perform(get("/api/transfers").header("Authorization", "Bearer fresh"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.history.length()").value(1))
                .andExpect(jsonPath("$.history[0].status").value("completed"));
        assertThat(wallet.calls(LegType.DEBIT)).isOne();
        assertThat(jdbc.queryForObject("""
                SELECT consumed_by IS NOT NULL AND source_mac IS NULL AND destination_mac IS NULL
                FROM transfer_intent WHERE id = ?
                """, Boolean.class, intent.id())).isTrue();
    }
}
