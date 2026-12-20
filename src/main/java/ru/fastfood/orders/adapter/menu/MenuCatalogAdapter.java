package ru.fastfood.orders.adapter.menu;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import ru.fastfood.menu.api.MenuDirectory;
import ru.fastfood.menu.api.MenuItemView;
import ru.fastfood.orders.application.port.MenuCatalog;
import ru.fastfood.orders.domain.MenuItemSnapshot;
import ru.fastfood.shared.domain.Money;

/** Адаптер к контексту Menu: переводит его модель в понятия Orders. */
@Component
class MenuCatalogAdapter implements MenuCatalog {

    private final MenuDirectory directory;

    MenuCatalogAdapter(MenuDirectory directory) {
        this.directory = directory;
    }

    @Override
    public Optional<MenuItemSnapshot> find(long menuItemId) {
        return directory.find(menuItemId).map(MenuCatalogAdapter::toSnapshot);
    }

    @Override
    public List<MenuItemSnapshot> availableItems() {
        return directory.all().stream()
                .filter(MenuItemView::available)
                .map(MenuCatalogAdapter::toSnapshot)
                .toList();
    }

    private static MenuItemSnapshot toSnapshot(MenuItemView view) {
        return new MenuItemSnapshot(view.id(), view.name(), new Money(view.price()), view.available());
    }
}
