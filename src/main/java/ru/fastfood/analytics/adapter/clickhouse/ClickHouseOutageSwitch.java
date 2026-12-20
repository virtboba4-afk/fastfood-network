package ru.fastfood.analytics.adapter.clickhouse;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;

/**
 * Имитация сбоя ClickHouse (переключается на странице «Система»).
 * Настоящий сбой воспроизводится так же — остановкой контейнера ClickHouse.
 */
@Component
public class ClickHouseOutageSwitch {

    private final AtomicBoolean down = new AtomicBoolean(false);

    public boolean isDown() {
        return down.get();
    }

    public void set(boolean value) {
        down.set(value);
    }
}
