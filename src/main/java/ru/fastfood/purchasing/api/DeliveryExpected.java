package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Создано ожидание поставки по отправленному заказу. */
public record DeliveryExpected(long deliveryId, long supplyOrderId, Instant occurredAt) implements DomainEvent {
}
