package com.interwallets.query.application;

import com.interwallets.query.api.QueryResponses.Movement;
import java.util.Comparator;

/**
 * Order of the consolidated movement view (RF-12, [?] D-02 provisional): newest first, then by account, then by id.
 * The same rule as the web ({@code compareMovements} in {@code lib/movements/movement-filters.ts}).
 *
 * <p>{@code occurredAt} is an {@link java.time.Instant} (BP-08), so the comparison is chronological by construction;
 * the former ISO-text comparison needed a parse per comparison and would sort {@code …:00Z} after {@code …:00.500Z}
 * within the same second if the text were compared.</p>
 */
public final class MovementOrder {

    public static final Comparator<Movement> NEWEST_FIRST = Comparator
            .comparing(Movement::occurredAt)
            .reversed()
            .thenComparing(Movement::accountId)
            .thenComparing(Movement::id);

    private MovementOrder() {
    }
}
