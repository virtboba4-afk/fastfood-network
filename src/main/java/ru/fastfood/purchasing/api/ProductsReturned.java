package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Отклонённая продукция возвращена поставщику. */
public record ProductsReturned(long deliveryId, Instant occurredAt) implements DomainEvent {
}
