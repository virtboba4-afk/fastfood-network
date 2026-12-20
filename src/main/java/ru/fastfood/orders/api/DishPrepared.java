package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Отдельная позиция заказа приготовлена. */
public record DishPrepared(long orderId, int lineNo, Instant occurredAt) implements DomainEvent {
}
