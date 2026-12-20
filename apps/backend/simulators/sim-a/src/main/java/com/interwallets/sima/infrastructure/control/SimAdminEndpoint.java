package com.interwallets.sima.infrastructure.control;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Control plane mounted on the management port under {@code /sim-admin} (base path is "/").
 *
 * <p>Examples: {@code GET /sim-admin}, {@code POST /sim-admin?latencyMs=500&failureRate=0.3},
 * {@code POST /sim-admin?down=true}, {@code POST /sim-admin?staleData=true},
 * {@code POST /sim-admin?incomplete=true}, {@code POST /sim-admin?resetData=true}.</p>
 */
@Component
@Endpoint(id = "sim-admin")
public class SimAdminEndpoint {

    private static final Logger log = LoggerFactory.getLogger(SimAdminEndpoint.class);

    private final SimControlState state;
    private final DataSource dataSource;

    public SimAdminEndpoint(SimControlState state, DataSource dataSource) {
        this.state = state;
        this.dataSource = dataSource;
    }

    @ReadOperation
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("latencyMs", state.getLatencyMs());
        body.put("failureRate", state.getFailureRate());
        body.put("down", state.isDown());
        body.put("staleData", state.isStaleData());
        body.put("incomplete", state.isIncomplete());
        body.put("requestCounts", state.requestCounts());
        return body;
    }

    // Spring Boot 4: an actuator parameter is mandatory unless it is @Nullable. Without it,
    // POST /sim-admin?resetData=true answered 400/415 when any other parameter was missing.
    @WriteOperation
    public Map<String, Object> configure(
            @Nullable Long latencyMs,
            @Nullable Double failureRate,
            @Nullable Boolean down,
            @Nullable Boolean staleData,
            @Nullable Boolean incomplete,
            @Nullable Boolean resetData) {
        if (latencyMs != null) {
            state.setLatencyMs(latencyMs);
        }
        if (failureRate != null) {
            state.setFailureRate(failureRate);
        }
        if (down != null) {
            state.setDown(down);
        }
        if (staleData != null) {
            state.setStaleData(staleData);
        }
        if (incomplete != null) {
            state.setIncomplete(incomplete);
        }
        if (Boolean.TRUE.equals(resetData)) {
            state.reset();
            ResourceDatabasePopulator populator =
                    new ResourceDatabasePopulator(new ClassPathResource("db/sim-reset.sql"));
            populator.execute(dataSource);
            log.info("sim-a synthetic data reset");
        }
        return status();
    }
}
