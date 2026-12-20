package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Заказ отменён до начала приготовления. */
public record CustomerOrderCancelled(long orderId, Instant occurredAt) implements DomainEvent {
}
