package ru.fastfood.purchasing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ru.fastfood.shared.domain.DomainEvent;

/**
 * Поставка принята целиком. Публичный факт Purchasing: по правилу оприходования
 * (StockReceiptPolicy) запускает ReceiveStock в Inventory.
 */
public record ProductsAccepted(long deliveryId, List<AcceptedLine> lines, Instant occurredAt) implements DomainEvent {

    /**
     * @param receiptKey ключ поступления «delivery-{id}/line-{n}» — по нему Inventory
     *                   не оприходует одну строку поставки дважды
     */
    public record AcceptedLine(String receiptKey, String productId, BigDecimal quantity, LocalDate expiryDate) {
    }
}
