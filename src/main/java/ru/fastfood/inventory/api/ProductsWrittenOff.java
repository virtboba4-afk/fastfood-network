package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Просроченные партии списаны. */
public record ProductsWrittenOff(String productId, BigDecimal quantity, int batches, Instant occurredAt)
        implements DomainEvent {
}
