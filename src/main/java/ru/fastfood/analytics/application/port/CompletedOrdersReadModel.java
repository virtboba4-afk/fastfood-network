package ru.fastfood.analytics.application.port;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import ru.fastfood.analytics.application.CompletedOrderFact;
import ru.fastfood.analytics.application.CompletedOrdersStats;

/**
 * Выходной порт к модели чтения CompletedOrdersStats (хранится в ClickHouse).
 * Запись идемпотентна: повторный факт по тому же заказу не меняет показатели.
 */
public interface CompletedOrdersReadModel {

    void upsert(List<CompletedOrderFact> facts);

    /** Итоги за полуинтервал [from, to), разбивка по дням в часовом поясе ресторана. */
    CompletedOrdersStats.Totals totals(Instant from, Instant to, ZoneId zone);
}
