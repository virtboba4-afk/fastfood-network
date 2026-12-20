package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Заказ оформлен и передан на кухню. */
public record CustomerOrderPlaced(long orderId, Instant occurredAt) implements DomainEvent {
}
