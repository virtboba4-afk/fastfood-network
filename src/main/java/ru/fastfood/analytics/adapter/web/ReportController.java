package ru.fastfood.analytics.adapter.web;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import ru.fastfood.analytics.application.CompletedOrdersStatsQueryHandler;
import ru.fastfood.shared.domain.BusinessRuleViolation;

/** Отчёт менеджера: читает только модель чтения в ClickHouse. */
@Controller
public class ReportController {

    private final CompletedOrdersStatsQueryHandler stats;
    private final Clock clock;

    public ReportController(CompletedOrdersStatsQueryHandler stats, Clock clock) {
        this.stats = stats;
        this.clock = clock;
    }

    @GetMapping("/report")
    public String report(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         Model model) {
        LocalDate today = LocalDate.now(clock);
        LocalDate f = from != null ? from : today;
        LocalDate t = to != null ? to : today;
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        try {
            model.addAttribute("stats", stats.handle(f, t));
        } catch (BusinessRuleViolation e) {
            model.addAttribute("reportError", e.getMessage());
        } catch (IllegalStateException | org.springframework.dao.DataAccessException e) {
            model.addAttribute("reportError", e.getMessage() == null
                    ? "Хранилище аналитики недоступно" : e.getMessage());
            model.addAttribute("storageDown", true);
        }
        return "report";
    }
}
