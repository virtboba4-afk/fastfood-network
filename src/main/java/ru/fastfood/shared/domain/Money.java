package ru.fastfood.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Денежная сумма в рублях, две цифры после запятой. Объект-значение. */
public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        if (amount == null) {
            throw new IllegalArgumentException("Сумма не задана");
        }
        if (amount.signum() < 0) {
            throw new BusinessRuleViolation("Сумма не может быть отрицательной");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money times(int multiplier) {
        return new Money(amount.multiply(BigDecimal.valueOf(multiplier)));
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString().replace('.', ',') + " ₽";
    }
}
