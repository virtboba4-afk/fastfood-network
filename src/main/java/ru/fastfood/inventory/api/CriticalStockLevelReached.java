package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/**
 * Пригодный запас опустился ниже критического уровня. Публичный факт Inventory:
 * даёт менеджеру информацию для решения о закупке.
 */
public record CriticalStockLevelReached(String productId, String productName, BigDecimal usableQuantity,
                                        BigDecimal criticalLevel, String unit, Instant occurredAt)
        implements DomainEvent {
}
