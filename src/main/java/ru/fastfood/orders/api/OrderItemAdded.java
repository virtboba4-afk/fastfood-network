package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** В черновик добавлена позиция. */
public record OrderItemAdded(long orderId, int lineNo, long menuItemId, int quantity, Instant occurredAt) implements DomainEvent {
}
