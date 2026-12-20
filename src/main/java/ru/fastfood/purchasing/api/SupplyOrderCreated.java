package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Заказ поставщику создан (черновик). */
public record SupplyOrderCreated(long supplyOrderId, String supplierId, Instant occurredAt) implements DomainEvent {
}
