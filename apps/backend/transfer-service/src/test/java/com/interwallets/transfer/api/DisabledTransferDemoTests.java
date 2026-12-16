package com.interwallets.transfer.api;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interwallets.transfer.application.TransferOperations;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

@SpringJUnitWebConfig(TransferControllerTests.MvcConfig.class)
@TestPropertySource(properties = {
        "app.security.audience=interwallets-api",
        "app.transfer.mock-enabled=false"
})
class DisabledTransferDemoTests {

    @Test
    void disablingDemoDoesNotExposeSeededAccountsOrAcceptCommands(WebApplicationContext context) throws Exception {
        assertTrue(context.getBeansOfType(TransferOperations.class).isEmpty());
        MockMvc mvc = TransferControllerTests.securedMvc(context);

        mvc.perform(get("/api/transfers").header("Authorization", "Bearer reader"))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/transfers")
                        .header("Authorization", "Bearer writer")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"account":"sauce-main","destination":"ceibo-main","cents":1000}
                                """))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/transfers/order/check").header("Authorization", "Bearer writer"))
                .andExpect(status().isServiceUnavailable());
    }
}
