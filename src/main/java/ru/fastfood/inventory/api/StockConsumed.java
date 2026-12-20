package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Зарегистрирован расход продукта (по FEFO). */
public record StockConsumed(String productId, BigDecimal quantity, Instant occurredAt) implements DomainEvent {
}
