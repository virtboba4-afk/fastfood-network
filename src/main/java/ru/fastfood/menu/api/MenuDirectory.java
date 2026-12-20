package ru.fastfood.menu.api;

import java.util.List;
import java.util.Optional;

/**
 * Опубликованный интерфейс контекста Menu (контекст развития).
 * Menu реализован упрощённо: данные берутся из таблицы menu_item.
 */
public interface MenuDirectory {

    Optional<MenuItemView> find(long id);

    List<MenuItemView> all();
}
