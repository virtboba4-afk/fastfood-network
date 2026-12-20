package ru.fastfood.menu.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import ru.fastfood.menu.api.MenuDirectory;
import ru.fastfood.menu.api.MenuItemView;

/** Имитатор контекста Menu: читает демонстрационное меню из таблицы menu_item. */
@Component
class JdbcMenuDirectory implements MenuDirectory {

    private final JdbcClient jdbc;

    JdbcMenuDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<MenuItemView> find(long id) {
        return jdbc.sql("select id, name, category, price, available from menu_item where id = :id")
                .param("id", id)
                .query(MenuItemView.class)
                .optional();
    }

    @Override
    public List<MenuItemView> all() {
        return jdbc.sql("select id, name, category, price, available from menu_item order by category, name")
                .query(MenuItemView.class)
                .list();
    }
}
