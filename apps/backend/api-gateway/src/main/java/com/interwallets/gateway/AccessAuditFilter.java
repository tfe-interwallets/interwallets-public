package com.interwallets.gateway;

import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Observe the final response, including requests rejected before a route is selected. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AccessAuditFilter implements WebFilter {
    private static final Logger AUDIT = LoggerFactory.getLogger("interwallets.audit.access");
    private final Optional<GatewayAuditArchive> archive;

    public AccessAuditFilter(Optional<GatewayAuditArchive> archive) {
        this.archive = archive;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var response = exchange.getResponse();
        response.beforeCommit(() -> {
            var status = response.getStatusCode();
            if (status == null || (status.value() != 401 && status.value() != 403)) {
                return Mono.empty();
            }
            var request = exchange.getRequest();
            return ReactiveSecurityContextHolder.getContext()
                    .mapNotNull(context -> context.getAuthentication())
                    .mapNotNull(auth -> auth.getPrincipal() instanceof Jwt jwt ? jwt.getSubject() : null)
                    .filter(subject -> subject.matches("[0-9a-fA-F-]{36}"))
                    .defaultIfEmpty("unknown")
                    .doOnNext(actor -> {
                        String method = switch (request.getMethod().name()) {
                            case "GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS" -> request.getMethod().name();
                            default -> "OTHER";
                        };
                        String event = "access_audit at=" + Instant.now() + " sub=" + actor
                                + " method=" + method + " area=" + area(request.getPath().value())
                                + " status=" + status.value() + " request=" + request.getId();
                        AUDIT.info("{}", event);
                        archive.ifPresent(target -> target.submit(event));
                    })
                    .then();
        });
        return chain.filter(exchange);
    }

    // Avoid path parameters, query strings, header values and request bodies.
    private static String area(String path) {
        for (String area : new String[]{"consent", "transfers", "balances", "movements"}) {
            if (path.equals("/api/" + area) || path.startsWith("/api/" + area + "/")) {
                return area;
            }
        }
        return "other";
    }
}
