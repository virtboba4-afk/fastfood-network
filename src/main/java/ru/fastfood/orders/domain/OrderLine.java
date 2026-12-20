package ru.fastfood.orders.domain;

import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Money;

/**
 * Позиция заказа — сущность внутри агрегата {@link CustomerOrder}.
 * Изменяется только через корень агрегата, поэтому методы изменения закрыты пакетом.
 */
public final class OrderLine {

    private final int lineNo;
    private final long menuItemId;
    private final String name;
    private final Money unitPrice;
    private int quantity;
    private boolean ready;

    OrderLine(int lineNo, long menuItemId, String name, Money unitPrice, int quantity, boolean ready) {
        if (quantity <= 0) {
            throw new BusinessRuleViolation("Количество позиции должно быть больше нуля");
        }
        this.lineNo = lineNo;
        this.menuItemId = menuItemId;
        this.name = name;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.ready = ready;
    }

    /** Восстановление из хранилища. */
    public static OrderLine restore(int lineNo, long menuItemId, String name, Money unitPrice,
                                    int quantity, boolean ready) {
        return new OrderLine(lineNo, menuItemId, name, unitPrice, quantity, ready);
    }

    void changeQuantity(int newQuantity) {
        if (newQuantity <= 0) {
            throw new BusinessRuleViolation("Количество позиции должно быть больше нуля");
        }
        this.quantity = newQuantity;
    }

    void markReady() {
        if (ready) {
            throw new BusinessRuleViolation("Позиция «" + name + "» уже отмечена готовой");
        }
        this.ready = true;
    }

    public Money total() {
        return unitPrice.times(quantity);
    }

    public int lineNo() {
        return lineNo;
    }

    public long menuItemId() {
        return menuItemId;
    }

    public String name() {
        return name;
    }

    public Money unitPrice() {
        return unitPrice;
    }

    public int quantity() {
        return quantity;
    }

    public boolean ready() {
        return ready;
    }
}
