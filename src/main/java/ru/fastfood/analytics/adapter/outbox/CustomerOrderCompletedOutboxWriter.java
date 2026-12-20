package ru.fastfood.analytics.adapter.outbox;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import ru.fastfood.analytics.application.CompletedOrderFact;
import ru.fastfood.orders.api.CustomerOrderCompleted;
import ru.fastfood.shared.outbox.Outbox;

/**
 * Подписчик на CustomerOrderCompleted: в той же транзакции, что и выдача заказа,
 * кладёт факт в outbox. Сам ClickHouse здесь не вызывается — его недоступность
 * не может помешать выдать заказ.
 */
@Component
class CustomerOrderCompletedOutboxWriter {

    static final String EVENT_TYPE = "CustomerOrderCompleted";

    private final Outbox outbox;

    CustomerOrderCompletedOutboxWriter(Outbox outbox) {
        this.outbox = outbox;
    }

    @EventListener
    void on(CustomerOrderCompleted event) {
        outbox.append(EVENT_TYPE, String.valueOf(event.orderId()),
                new CompletedOrderFact(event.orderId(), event.occurredAt(), event.totalAmount(), event.itemsCount()),
                event.occurredAt());
    }
}
