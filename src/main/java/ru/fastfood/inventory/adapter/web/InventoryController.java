package ru.fastfood.inventory.adapter.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.inventory.domain.StockItem;
import ru.fastfood.shared.domain.Quantity;
import ru.fastfood.web.Parse;

/** Склад: остатки, расход, списание просрочки, инвентаризация. */
@Controller
public class InventoryController {

    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/inventory")
    public String list(Model model) {
        model.addAttribute("items", inventory.all());
        model.addAttribute("today", inventory.today());
        return "inventory/list";
    }

    @GetMapping("/inventory/{productId}")
    public String show(@PathVariable String productId, Model model) {
        StockItem item = inventory.get(productId);
        model.addAttribute("item", item);
        model.addAttribute("today", inventory.today());
        model.addAttribute("pending", item.pendingCount().orElse(null));
        return "inventory/show";
    }

    @PostMapping("/inventory/write-off-all")
    public String writeOffAll(RedirectAttributes redirect) {
        int affected = inventory.writeOffAllExpiredProducts();
        redirect.addFlashAttribute("flashOk", affected == 0
                ? "Просроченных партий на складе нет"
                : "Просрочка списана по продуктам: " + affected);
        return "redirect:/inventory";
    }

    @PostMapping("/inventory/{productId}/consume")
    public String consume(@PathVariable String productId, @RequestParam String quantity,
                          RedirectAttributes redirect) {
        Quantity q = Parse.quantity(quantity);
        inventory.consume(productId, q);
        return done(productId, redirect, "Списано в расход: " + q);
    }

    @PostMapping("/inventory/{productId}/write-off")
    public String writeOff(@PathVariable String productId, RedirectAttributes redirect) {
        Quantity written = inventory.writeOffExpiredProducts(productId);
        return done(productId, redirect, written.isPositive()
                ? "Списана просрочка: " + written
                : "Просроченных партий нет");
    }

    @PostMapping("/inventory/{productId}/count")
    public String count(@PathVariable String productId, @RequestParam String counted,
                        RedirectAttributes redirect) {
        inventory.takeInventory(productId, Parse.quantity(counted));
        return done(productId, redirect, "Подсчёт зафиксирован. Остаток пока не изменён — нужна корректировка");
    }

    @PostMapping("/inventory/{productId}/adjust")
    public String adjust(@PathVariable String productId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                         LocalDate surplusExpiry,
                         RedirectAttributes redirect) {
        inventory.adjustInventory(productId, surplusExpiry);
        return done(productId, redirect, "Остаток скорректирован по результатам подсчёта");
    }

    private String done(String productId, RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashOk", message);
        return "redirect:/inventory/" + productId;
    }
}
