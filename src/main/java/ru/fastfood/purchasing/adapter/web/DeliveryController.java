package ru.fastfood.purchasing.adapter.web;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.application.port.SupplierCatalog;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.LineInspection;
import ru.fastfood.shared.domain.BusinessRuleViolation;

/** Поставки: приёмка продукции кладовщиком. */
@Controller
public class DeliveryController {

    private final PurchasingService purchasing;

    public DeliveryController(PurchasingService purchasing) {
        this.purchasing = purchasing;
    }

    @GetMapping("/deliveries")
    public String list(Model model) {
        model.addAttribute("deliveries", purchasing.recentDeliveries());
        model.addAttribute("supplierNames", supplierNames());
        return "deliveries/list";
    }

    @GetMapping("/deliveries/{id}")
    public String show(@PathVariable long id, Model model) {
        Delivery delivery = purchasing.delivery(id);
        model.addAttribute("delivery", delivery);
        model.addAttribute("supplierName",
                supplierNames().getOrDefault(delivery.supplierId(), delivery.supplierId()));
        return "deliveries/show";
    }

    @PostMapping("/deliveries/{id}/dispatch")
    public String dispatch(@PathVariable long id, RedirectAttributes redirect) {
        purchasing.registerDispatch(id);
        return done(id, redirect, "Отгрузка зарегистрирована");
    }

    @PostMapping("/deliveries/{id}/arrive")
    public String arrive(@PathVariable long id, RedirectAttributes redirect) {
        purchasing.registerArrival(id);
        return done(id, redirect, "Прибытие зарегистрировано");
    }

    @PostMapping("/deliveries/{id}/check")
    public String check(@PathVariable long id, @RequestParam boolean passed,
                        @RequestParam(required = false, defaultValue = "") String note,
                        @RequestParam Map<String, String> params, RedirectAttributes redirect) {
        List<LineInspection> inspections = new ArrayList<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getKey().startsWith("expiry_") && !e.getValue().isBlank()) {
                try {
                    inspections.add(new LineInspection(Integer.parseInt(e.getKey().substring(7)),
                            LocalDate.parse(e.getValue())));
                } catch (RuntimeException ex) {
                    throw new BusinessRuleViolation("Некорректный срок годности: «" + e.getValue() + "»");
                }
            }
        }
        purchasing.checkProducts(id, passed, inspections, note);
        return done(id, redirect, passed ? "Проверка выполнена: продукция годна" : "Проверка выполнена: выявлено несоответствие");
    }

    @PostMapping("/deliveries/{id}/accept")
    public String accept(@PathVariable long id, RedirectAttributes redirect) {
        purchasing.acceptProducts(id);
        return done(id, redirect, "Поставка принята, продукция оприходована на склад");
    }

    @PostMapping("/deliveries/{id}/reject")
    public String reject(@PathVariable long id, @RequestParam String reason, RedirectAttributes redirect) {
        purchasing.rejectProducts(id, reason);
        return done(id, redirect, "Поставка отклонена, оформлен возврат");
    }

    @PostMapping("/deliveries/{id}/return")
    public String confirmReturn(@PathVariable long id, RedirectAttributes redirect) {
        purchasing.confirmReturn(id);
        return done(id, redirect, "Возврат поставщику подтверждён");
    }

    private String done(long id, RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashOk", message);
        return "redirect:/deliveries/" + id;
    }

    private Map<String, String> supplierNames() {
        return purchasing.suppliers().stream().collect(Collectors.toMap(SupplierCatalog.Supplier::id,
                SupplierCatalog.Supplier::name, (a, b) -> a));
    }
}
