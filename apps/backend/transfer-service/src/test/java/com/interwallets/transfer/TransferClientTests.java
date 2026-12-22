package com.interwallets.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interwallets.transfer.api.TransferController;
import com.interwallets.transfer.application.PersistentTransferOperations;
import com.interwallets.transfer.application.TransferIntentService;
import com.interwallets.transfer.application.TransferValidationException;
import com.interwallets.transfer.application.TransferValidationException.Reason;
import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.application.port.TransferProvider.Operation;
import com.interwallets.transfer.domain.LegStatus;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.infrastructure.client.ConsentAccounts;
import com.interwallets.transfer.infrastructure.client.IntegrationProvider;
import com.interwallets.transfer.infrastructure.client.OperationGrantIssuer;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import com.interwallets.transfer.infrastructure.persistence.TransferIntentRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import com.interwallets.transfer.security.TransferAssurance;
import java.math.BigDecimal;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;

class TransferClientTests {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://internal");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final RestClient client = builder.build();
    private final ServiceIdentity identity = mock(ServiceIdentity.class);
    private final ConsentAccounts accounts = new ConsentAccounts(client, identity);
    private final Account source = new Account("sim-a", "A", "ARS", "customer-1");
    private final Account target = new Account("sim-b", "B", "ARS", "customer-2");

    @AfterEach
    void verifyRequests() {
        SecurityContextHolder.clearContext();
        server.verify();
    }

    private void authenticate(String clientId) {
        var user = Jwt.withTokenValue("user").header("alg", "RS256")
                .subject("owner").claim("azp", clientId).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(user));
    }

    @Test
    void persistentCatalogRecoversAfterConsentOutageAndOnlyReturnsMaskedAccounts() throws Exception {
        authenticate("web");
        var operations = new PersistentTransferOperations(accounts, mock(TransferIntentService.class),
                mock(TransferOrderRepository.class), mock(TransferIntentRepository.class), Optional.of(accounts),
                mock(TransferAssurance.class), Clock.systemUTC());
        var controller = new TransferController(Optional.empty(), Optional.empty(), Optional.of(operations));
        var mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
        var url = "http://internal/internal/consent/accounts?scope=TRANSFER";
        var id = UUID.randomUUID();
        server.expect(requestTo(url)).andExpect(header("Authorization", "Bearer user"))
                .andRespond(withServiceUnavailable());
        server.expect(requestTo(url)).andExpect(header("Authorization", "Bearer user"))
                .andRespond(withSuccess("""
                        [{"id":"%s","providerCode":"sim-a","externalAccountId":"A-0001",
                          "maskedRef":"****0001","currency":"ARS"}]
                        """.formatted(id), MediaType.APPLICATION_JSON));

        mvc.perform(get("/api/transfers/accounts")).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/transfers/accounts")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].maskedRef").value("****0001"))
                .andExpect(jsonPath("$[0].externalAccountId").doesNotExist());
    }

    @Test
    void onlyTheOwnerCanLoadTheTransferCatalog() {
        assertThatThrownBy(ServiceIdentity::user).isInstanceOf(AccessDeniedException.class);
        authenticate("transfer-service");
        assertThatThrownBy(ServiceIdentity::user).isInstanceOf(AccessDeniedException.class);
        authenticate("web");
        assertThatThrownBy(() -> accounts.list("other")).isInstanceOf(AccessDeniedException.class);
        UUID id = UUID.randomUUID();
        server.expect(requestTo("http://internal/internal/consent/accounts?scope=TRANSFER"))
                .andExpect(header("Authorization", "Bearer user"))
                .andRespond(withSuccess("""
                        [{"id":"%s","providerCode":"sim-a","externalAccountId":"A","currency":"ARS"}]
                        """.formatted(id), MediaType.APPLICATION_JSON));
        assertThat(accounts.authorizedAccount("owner", id)).contains(new Account("sim-a", "A", "ARS", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"access_token\":\" \"}"})
    void rejectsMissingTechnicalToken(String json) {
        server.expect(requestTo("http://internal/protocol/openid-connect/token"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        var service = new ServiceIdentity(client, "test");
        assertThatThrownBy(service::token).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void checksTheAuthorizedHolderWithTheServiceIdentity() {
        var service = new ServiceIdentity(client, "test");
        server.expect(requestTo("http://internal/protocol/openid-connect/token"))
                .andRespond(withSuccess("{\"access_token\":\"technical\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://internal/internal/consent/verify"))
                .andExpect(header("Authorization", "Bearer technical"))
                .andRespond(withSuccess("""
                        {"active":true,"providerCode":"sim-a","externalAccountId":"A",
                         "currency":"ARS","holder":"customer-1"}
                        """, MediaType.APPLICATION_JSON));
        assertThat(new ConsentAccounts(client, service).verify("owner", UUID.randomUUID(), UUID.randomUUID()))
                .contains(source);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"active\":false}", "{\"active\":true}", "{\"active\":true,\"holder\":\" \"}"})
    void refusesUnverifiedAccounts(String json) {
        when(identity.token()).thenReturn("technical");
        server.expect(requestTo("http://internal/internal/consent/verify"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        assertThat(accounts.verify("owner", UUID.randomUUID(), UUID.randomUUID())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "sim-a,A,ARS,AVAILABLE,10,", "sim-a,A,ARS,AVAILABLE,9,INSUFFICIENT_FUNDS",
            "sim-b,A,ARS,AVAILABLE,10,BALANCE_UNAVAILABLE", "sim-a,C,ARS,AVAILABLE,10,BALANCE_UNAVAILABLE",
            "sim-a,A,USD,AVAILABLE,10,BALANCE_UNAVAILABLE", "sim-a,A,ARS,LEDGER,10,BALANCE_UNAVAILABLE",
            "sim-a,A,ARS,AVAILABLE,null,BALANCE_UNAVAILABLE", "sim-b,B,ARS,LEDGER,10,"
    })
    void checksIdentityCurrencyAndTheCorrectBalance(String provider, String id, String currency,
            String type, String amount, Reason failure) {
        authenticate("web");
        var account = id.equals("B") ? target : source;
        var other = account == target ? source : target;
        server.expect(header("Authorization", "Bearer user")).andRespond(withSuccess("""
                [{"providerCode":"%s","externalAccountId":"%s","currency":"%s","type":"%s","amount":%s}]
                """.formatted(provider, id, currency, type, amount), MediaType.APPLICATION_JSON));
        var adapter = new IntegrationProvider(client, identity, mock(OperationGrantIssuer.class));
        if (failure == null) {
            adapter.validateTransfer(account, other, BigDecimal.TEN);
        } else {
            assertThatThrownBy(() -> adapter.validateTransfer(account, other, BigDecimal.TEN))
                    .isInstanceOf(TransferValidationException.class).hasMessage(failure.name());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "[null]", "[{},{}]"})
    void rejectsAmbiguousBalancesAndUnsupportedProviders(String json) {
        authenticate("web");
        var adapter = new IntegrationProvider(client, identity, mock(OperationGrantIssuer.class));
        var unknown = new Account("other", "C", "ARS", "customer-1");
        assertThatThrownBy(() -> adapter.validateTransfer(unknown, target, BigDecimal.ONE))
                .isInstanceOf(TransferValidationException.class).hasMessage(Reason.UNSUPPORTED_PROVIDER.name());
        assertThatThrownBy(() -> adapter.validateTransfer(source, unknown, BigDecimal.ONE))
                .isInstanceOf(TransferValidationException.class).hasMessage(Reason.UNSUPPORTED_PROVIDER.name());
        server.expect(header("Authorization", "Bearer user")).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> adapter.validateTransfer(source, target, BigDecimal.ONE))
                .isInstanceOf(TransferValidationException.class).hasMessage(Reason.BALANCE_UNAVAILABLE.name());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "CREDIT|{\"status\":\"CONFIRMED\",\"receipt\":\"ok\"}|CONFIRMED",
            "COMPENSATION|{\"status\":\"CONFIRMED\"}|UNKNOWN",
            "CREDIT|{\"status\":\"CONFIRMED\",\"receipt\":\" \"}|UNKNOWN",
            "CREDIT|{\"status\":\"FAILED\",\"rejection\":\"provider\"}|FAILED",
            "DEBIT|{\"status\":\"FAILED\",\"rejection\":\"balance\"}|FAILED",
            "CREDIT|{\"status\":\"FAILED\",\"rejection\":\"timeout\"}|UNKNOWN",
            "DEBIT|{\"status\":\"NOT_DISPATCHED\",\"rejection\":\"other\"}|UNKNOWN",
            "DEBIT|{\"status\":\"UNKNOWN\"}|UNKNOWN",
            "DEBIT|''|UNKNOWN"
    })
    void dispatchesSignedWritesAndOnlyAcceptsConclusiveEvidence(LegType type, String json, LegStatus expected)
            throws Exception {
        authenticate("web");
        when(identity.token()).thenReturn("technical");
        var key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPrivate();
        var issuer = new OperationGrantIssuer(Base64.getEncoder().encodeToString(key.getEncoded()));
        var adapter = new IntegrationProvider(client, identity, issuer);
        var operation = new Operation(UUID.randomUUID(), type, type == LegType.CREDIT ? target : source,
                BigDecimal.ONE, UUID.randomUUID(), UUID.randomUUID(),
                type == LegType.COMPENSATION ? UUID.randomUUID() : null);
        server.expect(header("Authorization", type == LegType.DEBIT ? "Bearer user" : "Bearer technical"))
                .andExpect(header("X-Correlation-Id", operation.correlationId().toString()))
                .andExpect(request -> assertThat(request.getHeaders().getFirst("X-Operation-Grant")).isNotBlank())
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        assertThat(adapter.prepare(operation).dispatch().status()).isEqualTo(expected);
    }
}
