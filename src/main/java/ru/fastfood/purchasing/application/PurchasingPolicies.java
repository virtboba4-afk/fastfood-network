package ru.fastfood.purchasing.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import ru.fastfood.purchasing.api.ProductsRejected;
import ru.fastfood.purchasing.api.SupplyOrderRejected;
import ru.fastfood.purchasing.api.SupplyOrderSent;

/**
 * Политики Purchasing. Выполняются синхронно, в транзакции
 * исходной команды: событие и его последствия фиксируются вместе.
 */
@Component
class PurchasingPolicies {

    private final PurchasingService purchasing;

    PurchasingPolicies(PurchasingService purchasing) {
        this.purchasing = purchasing;
    }

    /** «После отправки создать ожидание»: SupplyOrderSent → ScheduleDelivery. */
    @EventListener
    void on(SupplyOrderSent event) {
        purchasing.scheduleDelivery(event.supplyOrderId(), event.supplierId(), event.lines());
    }

    /** «При отказе отменить ожидание»: SupplyOrderRejected → CancelExpectedDelivery. */
    @EventListener
    void on(SupplyOrderRejected event) {
        purchasing.cancelExpectedDelivery(event.supplyOrderId());
    }

    /** «После отклонения оформить возврат»: ProductsRejected → RequestReturn. */
    @EventListener
    void on(ProductsRejected event) {
        purchasing.requestReturn(event.deliveryId());
    }
}
