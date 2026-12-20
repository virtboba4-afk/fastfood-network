package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Поставщик отгрузил поставку. */
public record DeliveryDispatched(long deliveryId, Instant occurredAt) implements DomainEvent {
}
