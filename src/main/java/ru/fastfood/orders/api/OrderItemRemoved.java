package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Позиция удалена из черновика. */
public record OrderItemRemoved(long orderId, int lineNo, Instant occurredAt) implements DomainEvent {
}
