package ru.fastfood.purchasing.domain;

import ru.fastfood.shared.domain.Quantity;

/** Строка заказа поставщику (объект-значение). */
public record SupplyOrderLine(int lineNo, String productId, String productName, String unit, Quantity quantity) {
}
