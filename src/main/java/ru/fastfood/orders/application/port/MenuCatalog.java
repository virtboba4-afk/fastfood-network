package ru.fastfood.orders.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.orders.domain.MenuItemSnapshot;

/**
 * Выходной порт к контексту Menu. Orders видит меню только в виде
 * {@link MenuItemSnapshot} и не зависит от модели меню.
 */
public interface MenuCatalog {

    Optional<MenuItemSnapshot> find(long menuItemId);

    List<MenuItemSnapshot> availableItems();
}
