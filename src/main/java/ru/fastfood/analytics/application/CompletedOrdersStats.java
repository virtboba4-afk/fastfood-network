package ru.fastfood.analytics.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Результат аналитического запроса: число выданных заказов и их общая сумма за период
 * (сумма выданных заказов, не выручка — оплата не моделируется).
 */
public record CompletedOrdersStats(LocalDate from, LocalDate to, long ordersCount, BigDecimal totalAmount,
                                   List<Daily> byDay) {

    public record Daily(LocalDate day, long ordersCount, BigDecimal totalAmount) {
    }

    /** То, что возвращает модель чтения: итог и разбивка по дням. */
    public record Totals(long ordersCount, BigDecimal totalAmount, List<Daily> byDay) {
    }
}
