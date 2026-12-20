package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Поставка физически прибыла в ресторан. */
public record DeliveryArrived(long deliveryId, Instant occurredAt) implements DomainEvent {
}
