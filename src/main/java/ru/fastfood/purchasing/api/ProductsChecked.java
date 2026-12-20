package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Продукция поставки проверена. */
public record ProductsChecked(long deliveryId, boolean passed, String note, Instant occurredAt) implements DomainEvent {
}
