package ru.fastfood.orders.domain;

import ru.fastfood.shared.domain.Money;

/**
 * Позиция меню глазами контекста Orders: только то, что нужно для заказа.
 * Название и цена копируются в заказ, поэтому последующее изменение меню
 * не меняет уже оформленный заказ.
 */
public record MenuItemSnapshot(long menuItemId, String name, Money price, boolean available) {
}
