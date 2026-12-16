package rw.gendanza.smartgas.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Order states and the allowed changes between them (SFR-02.3):
 * PENDING -> CONFIRMED | CANCELLED, CONFIRMED -> DISPATCHED | CANCELLED, DISPATCHED -> DELIVERED.
 * DELIVERED and CANCELLED are final.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    DISPATCHED,
    DELIVERED,
    CANCELLED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case PENDING -> EnumSet.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> EnumSet.of(DISPATCHED, CANCELLED);
            case DISPATCHED -> EnumSet.of(DELIVERED);
            case DELIVERED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canMoveTo(OrderStatus next) {
        return next != null && allowedNext().contains(next);
    }
}
