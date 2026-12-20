package ru.fastfood.orders.domain;

/** Жизненный цикл заказа посетителя. */
public enum CustomerOrderStatus {
    /** Черновик: состав можно менять. */
    DRAFT("Черновик"),
    /** Оформлен и передан на кухню, приготовление ещё не начато — отмена допустима. */
    PLACED("Передан на кухню"),
    /** Кухня начала готовить — отмена запрещена. */
    COOKING("Готовится"),
    /** Все позиции готовы, можно выдавать. */
    READY("Готов к выдаче"),
    /** Выдан посетителю. */
    COMPLETED("Выдан"),
    /** Отменён до начала приготовления. */
    CANCELLED("Отменён");

    private final String title;

    CustomerOrderStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
