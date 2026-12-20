package ru.fastfood.purchasing.api;

import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/** Поставка отклонена целиком: пригодный запас не увеличивается. */
public record ProductsRejected(long deliveryId, String reason, Instant occurredAt) implements DomainEvent {
}
