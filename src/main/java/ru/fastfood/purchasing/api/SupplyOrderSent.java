package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Заказ отправлен поставщику. */
public record SupplyOrderSent(long supplyOrderId, String supplierId, java.util.List<SupplyLine> lines, Instant occurredAt) implements DomainEvent {
}
