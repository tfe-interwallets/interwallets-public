package com.interwallets.query.application;

import com.interwallets.query.api.QueryResponses.Movement;
import java.time.Instant;
import java.util.Comparator;

/**
 * Order of the consolidated movement view (RF-12, [?] D-02 provisional): newest first, then by account, then by id.
 * The same rule as the web ({@code compareMovements} in {@code lib/movements/movement-filters.ts}).
 *
 * <p>It compares the instant, never the ISO text: {@code Instant.toString()} omits zero fractions, so as text
 * {@code …:00Z} would sort after {@code …:00.500Z} within the same second.</p>
 */
public final class MovementOrder {

    public static final Comparator<Movement> NEWEST_FIRST = Comparator
            .comparing((Movement movement) -> Instant.parse(movement.occurredAt()))
            .reversed()
            .thenComparing(Movement::accountId)
            .thenComparing(Movement::id);

    private MovementOrder() {
    }
}
