package com.interwallets.simb.infrastructure.control;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Applies latency, failure rate and full outage to provider requests (not to management). */
@Component
public class SimControlFilter extends OncePerRequestFilter {

    private final SimControlState state;

    public SimControlFilter(SimControlState state) {
        this.state = state;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        state.recordRequest(request.getMethod() + " " + request.getRequestURI());
        if (state.isDown()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "simulator is down");
            return;
        }
        long latency = state.getLatencyMs();
        if (latency > 0) {
            try {
                Thread.sleep(latency);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        if (state.shouldFail()) {
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "injected failure");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
