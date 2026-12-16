package com.interwallets.transfer.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interwallets.transfer.api.TransferResponses.OwnTransfer;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.application.TransferOperations;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.web.context.WebApplicationContext;

@SpringJUnitWebConfig(TransferControllerTests.MvcConfig.class)
@TestPropertySource(properties = {
        "app.security.audience=interwallets-api",
        "app.transfer.mock-enabled=false"
})
class TransferVerificationTests {

    @MockitoBean
    private TransferOperations operations;

    @Test
    void inconclusiveCheckPreservesPendingStatusWithoutDemoBalances(WebApplicationContext context) throws Exception {
        OwnTransfer pending = new OwnTransfer(
                "order-1", "Envío a B", "transfer", "a", "b",
                "2026-12-14T12:00:00Z", "pending", 10000L, null);
        TransferSnapshot snapshot = new TransferSnapshot(Map.of("a", 38000L), List.of(pending));
        when(operations.check("owner", "order-1"))
                .thenReturn(Optional.of(new TransferResult(snapshot, pending)));

        TransferControllerTests.securedMvc(context)
                .perform(post("/api/transfers/order-1/check").header("Authorization", "Bearer verifier"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfer.status").value("pending"))
                .andExpect(jsonPath("$.snapshot.history[0].status").value("pending"))
                .andExpect(jsonPath("$.snapshot.balances.sauce-main").doesNotHaveJsonPath());
    }
}
