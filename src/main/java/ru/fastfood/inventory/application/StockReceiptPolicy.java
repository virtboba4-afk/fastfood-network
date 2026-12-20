package ru.fastfood.inventory.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import ru.fastfood.purchasing.api.ProductsAccepted;
import ru.fastfood.shared.domain.Quantity;

/**
 * StockReceiptPolicy — правило оприходования между контекстами:
 * ProductsAccepted (Purchasing) → ReceiveStock (Inventory).
 *
 * <p>Выполняется в транзакции приёмки: поставка принята и продукция оприходована вместе,
 * либо, при ошибке оприходования, не происходит ни то ни другое. Inventory зависит только от
 * опубликованного события Purchasing (purchasing.api), а не от его модели.
 */
@Component
class StockReceiptPolicy {

    private final InventoryService inventory;

    StockReceiptPolicy(InventoryService inventory) {
        this.inventory = inventory;
    }

    @EventListener
    void on(ProductsAccepted event) {
        for (ProductsAccepted.AcceptedLine line : event.lines()) {
            inventory.receiveStock(line.productId(), line.receiptKey(), new Quantity(line.quantity()),
                    line.expiryDate());
        }
    }
}
