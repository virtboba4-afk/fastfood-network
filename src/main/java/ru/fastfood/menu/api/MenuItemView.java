package ru.fastfood.menu.api;

import java.math.BigDecimal;

public record MenuItemView(long id, String name, String category, BigDecimal price, boolean available) {
}
