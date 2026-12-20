package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Создан черновик заказа. */
public record OrderDraftCreated(long orderId, Instant occurredAt) implements DomainEvent {
}
