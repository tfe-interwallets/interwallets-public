// TODO: check validity (added quick to pass SonarQube Quality Gate check).
package com.interwallets.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierReactiveJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Starts the shared security auto-configuration in a servlet and in a reactive context, as the services and the
 * gateway do. The issuer points to a closed port: the decoders resolve it lazily, so the context still starts.
 */
class SecurityAutoConfigurationTests {

    private static final String[] PROPERTIES = {
            "app.security.audience=interwallets-api",
            "app.security.public-paths=/fallback",
            "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://127.0.0.1:1/realms/interwallets"};

    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ServletSecurityAutoConfiguration.class))
            .withUserConfiguration(ServletWebSecurity.class)
            .withPropertyValues(PROPERTIES);

    private final ReactiveWebApplicationContextRunner reactive = new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactiveSecurityAutoConfiguration.class))
            .withUserConfiguration(ReactiveWebSecurity.class)
            .withPropertyValues(PROPERTIES);

    @Test
    void servletServicesGetAStatelessResourceServer() {
        servlet.withPropertyValues("app.security.denied-paths=/internal/**").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(SecurityFilterChain.class);
            assertThat(context).hasBean("keycloakJwtAuthenticationConverter");
            assertThat(context.getBean(JwtDecoder.class)).isInstanceOf(SupplierJwtDecoder.class);
            assertThat(context).doesNotHaveBean(SecurityWebFilterChain.class);
        });
    }

    @Test
    void servletDecoderResolvesTheIssuerOnlyWhenATokenArrives() {
        servlet.run(context -> {
            assertThat(context).hasNotFailed();
            JwtDecoder decoder = context.getBean(JwtDecoder.class);

            assertThatException().isThrownBy(() -> decoder.decode("not-a-token"));
        });
    }

    @Test
    void servletBeansBackOffWhenTheServiceDeclaresItsOwn() {
        servlet.withBean("jwtDecoder", JwtDecoder.class, () -> token -> null).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(JwtDecoder.class)).isNotInstanceOf(SupplierJwtDecoder.class);
        });
    }

    @Test
    void theGatewayGetsAReactiveResourceServer() {
        reactive.withPropertyValues("app.security.denied-paths=/internal/**").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(SecurityWebFilterChain.class);
            assertThat(context).hasBean("keycloakJwtAuthenticationConverter");
            assertThat(context.getBean(ReactiveJwtDecoder.class)).isInstanceOf(SupplierReactiveJwtDecoder.class);
            assertThat(context).doesNotHaveBean(SecurityFilterChain.class);
        });
    }

    @Test
    void reactiveDecoderResolvesTheIssuerOnlyWhenATokenArrives() {
        reactive.run(context -> {
            assertThat(context).hasNotFailed();
            ReactiveJwtDecoder decoder = context.getBean(ReactiveJwtDecoder.class);

            assertThatException().isThrownBy(() -> decoder.decode("not-a-token").block());
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ServletWebSecurity {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebFluxSecurity
    static class ReactiveWebSecurity {

        @Bean
        org.springframework.security.core.userdetails.ReactiveUserDetailsService noUsers() {
            return username -> reactor.core.publisher.Mono.empty();
        }
    }
}
