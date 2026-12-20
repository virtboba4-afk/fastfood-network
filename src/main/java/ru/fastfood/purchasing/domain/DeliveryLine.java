package ru.fastfood.purchasing.domain;

import java.time.LocalDate;

import ru.fastfood.shared.domain.Quantity;

/**
 * Строка поставки. Срок годности становится известен при проверке продукции.
 */
public record DeliveryLine(int lineNo, String productId, String productName, String unit, Quantity quantity,
                           LocalDate expiryDate) {

    DeliveryLine withExpiry(LocalDate date) {
        return new DeliveryLine(lineNo, productId, productName, unit, quantity, date);
    }
}
