package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Поставщик отказал. */
public record SupplyOrderRejected(long supplyOrderId, String reason, Instant occurredAt) implements DomainEvent {
}
