package ru.fastfood.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import ru.fastfood.shared.domain.DomainEvent;

/** Продукция оприходована: на складе появилась новая партия. */
public record StockReceived(String productId, String receiptKey, BigDecimal quantity, LocalDate expiryDate,
                            Instant occurredAt) implements DomainEvent {
}
