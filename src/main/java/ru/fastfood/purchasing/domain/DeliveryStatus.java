package ru.fastfood.purchasing.domain;

public enum DeliveryStatus {
    EXPECTED("Ожидается"),
    DISPATCHED("Отгружена поставщиком"),
    ARRIVED("Прибыла, ждёт проверки"),
    CHECKED("Проверена"),
    ACCEPTED("Принята и оприходована"),
    REJECTED("Отклонена"),
    RETURN_REQUESTED("Возврат оформлен"),
    RETURNED("Возвращена поставщику"),
    CANCELLED("Отменена");

    private final String title;

    DeliveryStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
