package ru.fastfood.purchasing.api;

import java.math.BigDecimal;

/** Строка закупки в опубликованных событиях Purchasing. */
public record SupplyLine(String productId, String productName, String unit, BigDecimal quantity) {
}
