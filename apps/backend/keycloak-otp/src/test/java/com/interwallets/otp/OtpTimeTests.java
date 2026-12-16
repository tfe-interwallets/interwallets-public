package com.interwallets.otp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.mockito.ArgumentCaptor;

class OtpTimeTests {
    @Test
    void recordsTheFactorTimeBeforeCompletingTheFlow() {
        var context = mock(AuthenticationFlowContext.class);
        var session = mock(AuthenticationSessionModel.class);
        when(context.getAuthenticationSession()).thenReturn(session);
        var factory = new OtpTimeFactory();
        var authenticator = factory.create(null);
        var timestamp = ArgumentCaptor.forClass(String.class);

        long start = Instant.now().getEpochSecond();
        authenticator.authenticate(context);
        var sequence = inOrder(context, session);
        sequence.verify(session).setUserSessionNote(eq("otp_verified_at"), timestamp.capture());
        sequence.verify(context).success();
        assertThat(Long.parseLong(timestamp.getValue())).isBetween(start, Instant.now().getEpochSecond());
        assertThat(authenticator.requiresUser()).isTrue();
        assertThat(authenticator.configuredFor(null, null, null)).isTrue();
    }

    @Test
    void exposesOnlyRequiredAndDisabledExecutionsAndDoesNotEnrollUsers() {
        var factory = new OtpTimeFactory();
        assertThat(factory.getId()).isEqualTo("interwallets-record-otp");
        assertThat(factory.getDisplayType()).isNotBlank();
        assertThat(factory.getHelpText()).isNotBlank();
        assertThat(factory.getRequirementChoices()).containsExactly(Requirement.REQUIRED, Requirement.DISABLED);
        assertThat(factory.isConfigurable()).isFalse();
        assertThat(factory.isUserSetupAllowed()).isFalse();
        assertThat(factory.getConfigProperties()).isEmpty();
        assertThat(factory.getReferenceCategory()).isNull();
        var context = mock(AuthenticationFlowContext.class);
        factory.create(null).action(context);
        verify(context).attempted();
    }
}
