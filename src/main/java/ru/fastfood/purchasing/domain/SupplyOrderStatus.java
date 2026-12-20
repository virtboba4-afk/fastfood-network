package ru.fastfood.purchasing.domain;

public enum SupplyOrderStatus {
    DRAFT("Черновик"),
    SENT("Отправлен поставщику"),
    CONFIRMED("Подтверждён поставщиком"),
    REJECTED("Отклонён поставщиком");

    private final String title;

    SupplyOrderStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
