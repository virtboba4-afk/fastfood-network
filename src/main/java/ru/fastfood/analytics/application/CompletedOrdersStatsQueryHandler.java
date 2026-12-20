package ru.fastfood.analytics.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;
import ru.fastfood.shared.domain.BusinessRuleViolation;

/**
 * CQRS, сторона запросов: отчёт по выданным заказам. Читает только модель чтения
 * в ClickHouse и никогда не обращается к модели записи (PostgreSQL).
 */
@Service
public class CompletedOrdersStatsQueryHandler {

    private final CompletedOrdersReadModel readModel;
    private final Clock clock;

    public CompletedOrdersStatsQueryHandler(CompletedOrdersReadModel readModel, Clock clock) {
        this.readModel = readModel;
        this.clock = clock;
    }

    /** Период задаётся датами ресторана включительно: [from 00:00, to+1 00:00) по его часовому поясу. */
    public CompletedOrdersStats handle(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BusinessRuleViolation("Начало периода позже окончания");
        }
        ZoneId zone = clock.getZone();
        CompletedOrdersStats.Totals totals = readModel.totals(
                from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant(),
                zone);
        return new CompletedOrdersStats(from, to, totals.ordersCount(), totals.totalAmount(), totals.byDay());
    }
}
