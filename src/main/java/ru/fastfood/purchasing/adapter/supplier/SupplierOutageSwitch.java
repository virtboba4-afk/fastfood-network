package ru.fastfood.purchasing.adapter.supplier;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;

/** Имитация недоступности системы поставщика. */
@Component
public class SupplierOutageSwitch {

    private final AtomicBoolean down = new AtomicBoolean(false);

    public boolean isDown() {
        return down.get();
    }

    public void set(boolean value) {
        down.set(value);
    }
}
