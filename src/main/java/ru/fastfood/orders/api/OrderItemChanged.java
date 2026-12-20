package ru.fastfood.orders.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Изменено количество позиции черновика. */
public record OrderItemChanged(long orderId, int lineNo, int quantity, Instant occurredAt) implements DomainEvent {
}
