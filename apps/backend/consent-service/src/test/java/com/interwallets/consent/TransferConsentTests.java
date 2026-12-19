package com.interwallets.consent;

import static com.interwallets.consent.domain.consent.ConsentScope.READ;
import static com.interwallets.consent.domain.consent.ConsentScope.TRANSFER;
import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.consent.application.ProviderLinkService;
import com.interwallets.consent.application.model.ActiveAccount;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false", "app.transfer.integrated=true", "spring.cloud.function.definition="})
@Import(ConsentProviderApiTests.TestConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class TransferConsentTests {
    private static final String USER = UUID.randomUUID().toString();
    private static final String OTHER = UUID.randomUUID().toString();

    @Container
    static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("TRANSFER_PRIMARY_SUBJECT", () -> USER);
        registry.add("TRANSFER_SECONDARY_SUBJECT", () -> OTHER);
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    ProviderLinkService links;

    @Autowired
    com.interwallets.consent.application.TransferAuthorization authorization;

    @Test
    void resolvesAnOldAccountOnlyAfterItsOwnerReauthorizesTheSameWallet() {
        links.link(USER, "sim-b", TRANSFER);
        var account = links.activeAccounts(USER, TRANSFER).stream()
                .filter(a -> a.externalAccountId().equals("B10003")).findFirst().orElseThrow();
        UUID order = UUID.randomUUID();
        links.revoke(USER, "sim-b");
        assertThat(authorization.verify(USER, account.id(), order).active()).isFalse();
        links.link(USER, "sim-b", READ);
        assertThat(authorization.verify(USER, account.id(), order).active()).isFalse();
        links.link(USER, "sim-b", TRANSFER);
        assertThat(authorization.verify(OTHER, account.id(), order).active()).isFalse();
        var restored = authorization.verify(USER, account.id(), order);
        assertThat(restored.active()).isTrue();
        assertThat(restored.holder()).isEqualTo("customer-2");
        assertThat(restored.externalAccountId()).isEqualTo("B10003");
        links.revoke(USER, "sim-b");
    }

    @Test
    void syncsWithoutGrantingTransferByDefault() {
        links.link(USER, "sim-a", READ);
        assertThat(links.activeAccounts(USER, TRANSFER)).isEmpty();
        var original = links.activeAccounts(USER, READ);
        assertThat(original).extracting(ActiveAccount::externalAccountId)
                .containsExactlyInAnyOrder("A-0001", "A-0002", "A-0003");

        Runnable upgrade = () -> links.link(USER, "sim-a", TRANSFER);
        CompletableFuture.allOf(CompletableFuture.runAsync(upgrade), CompletableFuture.runAsync(upgrade)).join();
        assertThat(links.activeAccounts(USER, TRANSFER)).containsExactlyInAnyOrderElementsOf(original);
        links.link(OTHER, "sim-a", TRANSFER);
        assertThat(links.activeAccounts(OTHER, TRANSFER)).extracting(ActiveAccount::externalAccountId)
                .containsExactly("A-1001");
        links.revoke(USER, "sim-a");
        assertThat(links.activeAccounts(USER, TRANSFER)).isEmpty();
    }

    @Test
    void thirdProviderIsReadOnlyAndIsolatedByOwner() {
        links.link(USER, "sim-c", READ);
        links.link(OTHER, "sim-c", READ);
        var accounts = links.activeAccounts(USER, READ).stream().filter(a -> a.providerCode().equals("sim-c")).toList();
        assertThat(accounts).extracting(ActiveAccount::externalAccountId).containsExactlyInAnyOrder("10001", "10002");
        assertThat(links.activeAccounts(OTHER, READ)).noneMatch(a -> a.providerCode().equals("sim-c"));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> links.link(USER, "sim-c", TRANSFER))
                .isInstanceOf(com.interwallets.consent.domain.consent.InvalidScopeException.class);
        assertThat(links.activeAccounts(USER, TRANSFER)).noneMatch(a -> a.providerCode().equals("sim-c"));
        assertThat(authorization.verify(USER, accounts.getFirst().id(), UUID.randomUUID()).active()).isFalse();
        links.revoke(USER, "sim-c");
        links.revoke(OTHER, "sim-c");
        assertThat(links.activeAccounts(USER, READ)).noneMatch(a -> a.providerCode().equals("sim-c"));
    }

    @Test
    void unmappedSubjectReceivesNoAccounts() {
        String subject = UUID.randomUUID().toString();
        links.link(subject, "sim-b", READ);
        assertThat(links.activeAccounts(subject, READ)).isEmpty();
    }
}
