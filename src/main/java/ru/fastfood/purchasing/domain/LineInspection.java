package ru.fastfood.purchasing.domain;

import java.time.LocalDate;

/** Результат проверки одной строки поставки: срок годности с маркировки. */
public record LineInspection(int lineNo, LocalDate expiryDate) {
}
