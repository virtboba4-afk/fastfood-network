package ru.fastfood.orders.api;

import java.math.BigDecimal;
import java.time.Instant;

import ru.fastfood.shared.domain.DomainEvent;

/**
 * Заказ выдан посетителю. Публичный факт контекста Orders: по нему строится
 * аналитическое представление CompletedOrdersStats.
 *
 * @param orderId     идентификатор заказа — ключ идемпотентности в аналитике
 * @param occurredAt  время выдачи
 * @param totalAmount зафиксированная сумма заказа (не выручка: оплата не моделируется)
 * @param itemsCount  число единиц в заказе
 */
public record CustomerOrderCompleted(long orderId, Instant occurredAt, BigDecimal totalAmount, int itemsCount)
        implements DomainEvent {
}
