package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Кухня начала готовить заказ; с этого момента отмена запрещена. */
public record CookingStarted(long orderId, Instant occurredAt) implements DomainEvent {
}
