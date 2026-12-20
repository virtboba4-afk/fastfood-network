package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Остаток скорректирован по результатам инвентаризации; delta со знаком. */
public record InventoryAdjusted(String productId, BigDecimal delta, Instant occurredAt) implements DomainEvent {
}
