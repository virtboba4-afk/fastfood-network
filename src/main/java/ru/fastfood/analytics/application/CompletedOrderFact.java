package ru.fastfood.analytics.application;

import java.math.BigDecimal;
import java.time.Instant;

/** Факт выдачи заказа в модели чтения: только поля, нужные отчёту. */
public record CompletedOrderFact(long orderId, Instant completedAt, BigDecimal totalAmount, int itemsCount) {
}
