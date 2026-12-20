package ru.fastfood.orders.domain;

import java.time.Instant;

/** Запись истории заказа: в какое состояние и когда он перешёл. */
public record StatusChange(CustomerOrderStatus status, Instant at) {
}
