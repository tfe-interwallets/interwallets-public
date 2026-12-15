package com.interwallets.query.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.query.api.QueryResponses.Movement;
import com.interwallets.query.api.QueryResponses.MovementKind;
import com.interwallets.query.api.QueryResponses.MovementStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovementOrderTests {

    @Test
    void comparesInstantsNotText() {
        // As text, "…:00Z" > "…:00.500Z" ('Z' > '.'), which would put the earlier movement first.
        Movement earlier = movement("sim-a:1", "acc-a", "2026-12-12T10:00:00Z");
        Movement later = movement("sim-b:1", "acc-b", "2026-12-12T10:00:00.500Z");

        assertThat(sorted(earlier, later)).containsExactly(later, earlier);
    }

    @Test
    void breaksTiesByAccountThenId() {
        Movement accountB = movement("sim-a:1", "acc-b", "2026-12-12T10:00:00Z");
        Movement accountA2 = movement("sim-a:3", "acc-a", "2026-12-12T10:00:00Z");
        Movement accountA1 = movement("sim-a:2", "acc-a", "2026-12-12T10:00:00.000Z");

        assertThat(sorted(accountB, accountA2, accountA1)).containsExactly(accountA1, accountA2, accountB);
    }

    private static List<Movement> sorted(Movement... movements) {
        List<Movement> list = new ArrayList<>(List.of(movements));
        list.sort(MovementOrder.NEWEST_FIRST);
        return list;
    }

    private static Movement movement(String id, String accountId, String occurredAt) {
        return new Movement(id, accountId, "Compra", MovementKind.DEBIT, MovementStatus.COMPLETED,
                Instant.parse(occurredAt), -100, "ARS");
    }
}
