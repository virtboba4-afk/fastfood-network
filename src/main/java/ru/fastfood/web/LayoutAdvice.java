package ru.fastfood.web;

import java.time.Clock;
import java.time.LocalDate;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import ru.fastfood.shared.infrastructure.DemoClock;

/** Данные для общей шапки страниц. */
@ControllerAdvice
public class LayoutAdvice {

    private final Clock clock;
    private final Fmt fmt;

    public LayoutAdvice(Clock clock, Fmt fmt) {
        this.clock = clock;
        this.fmt = fmt;
    }

    @ModelAttribute("restaurantDate")
    public String restaurantDate() {
        return fmt.date(LocalDate.now(clock));
    }

    @ModelAttribute("shiftDays")
    public long shiftDays() {
        return clock instanceof DemoClock demo ? demo.offsetDays() : 0;
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }
}
