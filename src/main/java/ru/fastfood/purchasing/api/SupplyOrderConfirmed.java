package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Поставщик подтвердил заказ. */
public record SupplyOrderConfirmed(long supplyOrderId, java.time.LocalDate expectedDate, Instant occurredAt) implements DomainEvent {
}
