package ru.fastfood.web;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

import ru.fastfood.shared.domain.Money;
import ru.fastfood.shared.domain.Quantity;

/** Форматирование для шаблонов (бин «fmt»): время в поясе ресторана, деньги, количества. */
@Component("fmt")
public class Fmt {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final Clock clock;

    public Fmt(Clock clock) {
        this.clock = clock;
    }

    public String dt(Instant instant) {
        return instant == null ? "—" : DATE_TIME.format(instant.atZone(clock.getZone()));
    }

    public String date(LocalDate date) {
        return date == null ? "—" : DATE.format(date);
    }

    public String money(Money money) {
        return money == null ? "—" : money(money.amount());
    }

    public String money(BigDecimal amount) {
        if (amount == null) {
            return "—";
        }
        return format("#,##0.00", amount) + " ₽";
    }

    public String qty(Quantity quantity) {
        return quantity == null ? "—" : qty(quantity.value());
    }

    public String qty(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        return format("#,##0.###", value);
    }

    private static String format(String pattern, BigDecimal value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("ru"));
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat(pattern, symbols).format(value);
    }
}
