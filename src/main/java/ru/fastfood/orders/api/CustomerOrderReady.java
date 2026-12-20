package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Все позиции приготовлены, заказ можно выдавать. */
public record CustomerOrderReady(long orderId, Instant occurredAt) implements DomainEvent {
}
