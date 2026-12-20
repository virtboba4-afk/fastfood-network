package ru.fastfood.shared.application;

/** Агрегат изменён другим пользователем между чтением и записью (оптимистическая блокировка). */
public class ConcurrencyConflict extends RuntimeException {

    public ConcurrencyConflict(String message) {
        super(message);
    }
}
