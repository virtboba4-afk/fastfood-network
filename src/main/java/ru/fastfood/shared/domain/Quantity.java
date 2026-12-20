package ru.fastfood.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Неотрицательное количество продукта (кг, л, шт.) с точностью до 0,001. Объект-значение. */
public record Quantity(BigDecimal value) implements Comparable<Quantity> {

    public static final Quantity ZERO = new Quantity(BigDecimal.ZERO);

    public Quantity {
        if (value == null) {
            throw new IllegalArgumentException("Количество не задано");
        }
        if (value.signum() < 0) {
            throw new BusinessRuleViolation("Количество не может быть отрицательным");
        }
        value = value.setScale(3, RoundingMode.HALF_UP);
    }

    public static Quantity of(String value) {
        return new Quantity(new BigDecimal(value));
    }

    public static Quantity of(long value) {
        return new Quantity(BigDecimal.valueOf(value));
    }

    public Quantity plus(Quantity other) {
        return new Quantity(value.add(other.value));
    }

    public Quantity minus(Quantity other) {
        return new Quantity(value.subtract(other.value));
    }

    public Quantity min(Quantity other) {
        return compareTo(other) <= 0 ? this : other;
    }

    public boolean isZero() {
        return value.signum() == 0;
    }

    public boolean isPositive() {
        return value.signum() > 0;
    }

    public boolean isLessThan(Quantity other) {
        return compareTo(other) < 0;
    }

    @Override
    public int compareTo(Quantity other) {
        return value.compareTo(other.value);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Quantity q && value.compareTo(q.value) == 0;
    }

    @Override
    public int hashCode() {
        return value.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        // Русская запись: десятичная запятая («9,5 кг»)
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
