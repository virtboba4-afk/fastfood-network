package ru.fastfood.inventory.domain;

import java.time.Instant;
import java.time.LocalDate;

import ru.fastfood.shared.domain.Quantity;

/**
 * Партия продукта на складе — сущность внутри агрегата {@link StockItem}.
 * Партия с нулевым остатком не удаляется: по ней видно, что поступление уже учтено.
 *
 * @param receiptKey ключ поступления (например, «поставка 12 / строка 3»), уникален;
 *                   по нему повторная обработка одного поступления не создаёт вторую партию
 */
public record StockBatch(long id, String receiptKey, Quantity quantity, LocalDate expiryDate, Instant receivedAt) {

    /**
     * Срок годности трактуется включительно по дате ресторана:
     * в день окончания срока партия ещё пригодна, на следующий день — просрочена.
     */
    public boolean isExpiredOn(LocalDate restaurantDate) {
        return restaurantDate.isAfter(expiryDate);
    }

    public boolean isUsableOn(LocalDate restaurantDate) {
        return quantity.isPositive() && !isExpiredOn(restaurantDate);
    }

    StockBatch withQuantity(Quantity newQuantity) {
        return new StockBatch(id, receiptKey, newQuantity, expiryDate, receivedAt);
    }
}
