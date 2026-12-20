package ru.fastfood.web;

import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

/** Разбор значений из форм с понятными сообщениями об ошибке. */
public final class Parse {

    private Parse() {
    }

    public static Quantity quantity(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessRuleViolation("Укажите количество");
        }
        try {
            return Quantity.of(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new BusinessRuleViolation("Некорректное количество: «" + text + "»");
        }
    }
}
