package ru.fastfood.analytics;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import ru.fastfood.analytics.adapter.clickhouse.ClickHouseCompletedOrdersStore;
import ru.fastfood.analytics.adapter.clickhouse.ClickHouseOutageSwitch;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.CompletedOrdersStatsQueryHandler;
import ru.fastfood.orders.application.CustomerOrderService;
import ru.fastfood.shared.outbox.OutboxMonitor;
import ru.fastfood.shared.outbox.OutboxRelay;
import ru.fastfood.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Обновление CompletedOrdersStats: после выдачи заказа, без повторного учёта
 * при повторной обработке и с восстановлением после сбоя ClickHouse.
 */
class CompletedOrdersAnalyticsIT extends IntegrationTest {

    @Autowired CustomerOrderService orders;
    @Autowired OutboxRelay relay;
    @Autowired OutboxMonitor outboxMonitor;
    @Autowired CompletedOrdersStatsQueryHandler report;
    @Autowired ClickHouseOutageSwitch outage;
    @Autowired ClickHouseCompletedOrdersStore store;
    @Autowired JdbcClient jdbc;
    @Autowired Clock clock;

    long burger;
    long fries;

    @BeforeEach
    void menu() {
        relay.relay(); // доставить всё, что осталось от предыдущих тестов
        burger = 9001;
        fries = 9002;
        jdbc.sql("""
                insert into menu_item (id, name, category, price, available) values
                (9001, 'Тест-бургер', 'Тест', 250.00, true),
                (9002, 'Тест-картофель', 'Тест', 120.50, true)
                on conflict (id) do nothing
                """).update();
    }

    @AfterEach
    void restore() {
        outage.set(false);
    }

    @Test
    void reportChangesAfterOrderIsCompleted() {
        CompletedOrdersStats before = todayReport();

        completeOrder(); // 2 × 250 + 120.50 = 620.50
        assertThat(todayReport().ordersCount())
                .as("до доставки из outbox отчёт ещё не обновлён")
                .isEqualTo(before.ordersCount());

        relay.relay();

        CompletedOrdersStats after = todayReport();
        assertThat(after.ordersCount()).isEqualTo(before.ordersCount() + 1);
        assertThat(after.totalAmount()).isEqualByComparingTo(before.totalAmount().add(new BigDecimal("620.50")));
    }

    @Test
    void repeatedDeliveryDoesNotCountOrderTwice() {
        completeOrder();
        relay.relay();
        CompletedOrdersStats once = todayReport();

        outboxMonitor.requeueLastProcessed(5);
        assertThat(relay.relay()).isPositive();

        CompletedOrdersStats twice = todayReport();
        assertThat(twice.ordersCount()).isEqualTo(once.ordersCount());
        assertThat(twice.totalAmount()).isEqualByComparingTo(once.totalAmount());
    }

    @Test
    void analyticsRecoversAfterClickHouseFailure() {
        CompletedOrdersStats before = todayReport();
        outage.set(true);

        long orderId = completeOrder();
        assertThat(orders.get(orderId).status().name())
                .as("заказ выдан и сохранён в PostgreSQL, несмотря на сбой аналитики")
                .isEqualTo("COMPLETED");

        assertThat(relay.relay()).isZero();
        assertThat(outboxMonitor.status().pending()).isEqualTo(1);
        assertThat(outboxMonitor.status().lastError()).contains("ClickHouse");
        assertThatThrownBy(this::todayReport).hasMessageContaining("ClickHouse");

        outage.set(false);
        assertThat(relay.relay()).isEqualTo(1);
        assertThat(outboxMonitor.status().pending()).isZero();
        assertThat(todayReport().ordersCount()).isEqualTo(before.ordersCount() + 1);
    }

    @Test
    void readModelCanBeRebuiltFromOutboxAfterDataLoss() throws Exception {
        completeOrder();
        relay.relay();
        CompletedOrdersStats original = todayReport();

        store.truncate(); // ClickHouse «потерял» данные
        assertThat(todayReport().ordersCount()).isZero();

        outboxMonitor.requeueAll("CustomerOrderCompleted");
        while (relay.relay() > 0) {
            // доставляем, пока очередь не опустеет
        }

        CompletedOrdersStats rebuilt = todayReport();
        assertThat(rebuilt.ordersCount()).isEqualTo(original.ordersCount());
        assertThat(rebuilt.totalAmount()).isEqualByComparingTo(original.totalAmount());
    }

    @Test
    void cancelledOrdersAreNotCounted() {
        CompletedOrdersStats before = todayReport();
        long orderId = orders.createDraft();
        orders.addItem(orderId, burger, 1);
        orders.place(orderId);
        orders.cancel(orderId);
        relay.relay();
        assertThat(todayReport().ordersCount()).isEqualTo(before.ordersCount());
    }

    private long completeOrder() {
        long orderId = orders.createDraft();
        orders.addItem(orderId, burger, 2);
        orders.addItem(orderId, fries, 1);
        orders.place(orderId);
        orders.startCooking(orderId);
        orders.markDishPrepared(orderId, 1);
        orders.markDishPrepared(orderId, 2);
        orders.complete(orderId);
        return orderId;
    }

    private CompletedOrdersStats todayReport() {
        LocalDate today = LocalDate.now(clock);
        return report.handle(today, today);
    }
}
