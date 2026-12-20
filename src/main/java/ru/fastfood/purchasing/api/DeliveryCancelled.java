package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Ожидание поставки отменено (отказ поставщика до отгрузки). */
public record DeliveryCancelled(long deliveryId, long supplyOrderId, Instant occurredAt) implements DomainEvent {
}
