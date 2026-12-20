package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Зафиксирован результат подсчёта при инвентаризации (корректировка ещё не применена). */
public record InventoryTaken(String productId, BigDecimal countedQuantity, BigDecimal bookQuantity, Instant occurredAt)
        implements DomainEvent {
}
