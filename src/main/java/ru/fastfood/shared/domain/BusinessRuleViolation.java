package ru.fastfood.shared.domain;

/**
 * Нарушение бизнес-правила (инварианта агрегата). Операция отклоняется целиком,
 * состояние агрегата не меняется.
 */
public class BusinessRuleViolation extends RuntimeException {

    public BusinessRuleViolation(String message) {
        super(message);
    }
}
