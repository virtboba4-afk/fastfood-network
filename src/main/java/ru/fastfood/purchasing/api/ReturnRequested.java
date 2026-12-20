package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Оформлен возврат отклонённой продукции. */
public record ReturnRequested(long deliveryId, Instant occurredAt) implements DomainEvent {
}
