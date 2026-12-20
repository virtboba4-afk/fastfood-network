package ru.fastfood.purchasing.adapter.web;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.purchasing.adapter.readmodel.ReplenishmentNeeds;
import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.application.port.SupplierCatalog;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.web.Parse;

/** Закупки: потребность в пополнении и заказы поставщикам. */
@Controller
public class PurchasingController {

    private final PurchasingService purchasing;
    private final ReplenishmentNeeds needs;

    public PurchasingController(PurchasingService purchasing, ReplenishmentNeeds needs) {
        this.purchasing = purchasing;
        this.needs = needs;
    }

    @GetMapping("/purchasing")
    public String index(Model model) {
        List<SupplierCatalog.Supplier> suppliers = purchasing.suppliers();
        model.addAttribute("needs", needs.open());
        model.addAttribute("suppliers", suppliers);
        model.addAttribute("supplierNames", names(suppliers));
        model.addAttribute("orders", purchasing.recentSupplyOrders());
        return "purchasing/index";
    }

    @PostMapping("/purchasing/needs/order")
    public String orderForNeed(@RequestParam String productId, @RequestParam String supplierId,
                               @RequestParam String quantity, RedirectAttributes redirect) {
        long id = purchasing.createSupplyOrder(supplierId);
        purchasing.addLine(id, productId, Parse.quantity(quantity));
        redirect.addFlashAttribute("flashOk", "Создан черновик заказа поставщику №" + id
                + ". Проверьте состав и отправьте поставщику");
        return "redirect:/purchasing/orders/" + id;
    }

    @PostMapping("/purchasing/needs/dismiss")
    public String dismiss(@RequestParam String productId, RedirectAttributes redirect) {
        needs.dismiss(productId);
        redirect.addFlashAttribute("flashOk", "Потребность отложена");
        return "redirect:/purchasing";
    }

    @PostMapping("/purchasing/orders")
    public String create(@RequestParam String supplierId) {
        return "redirect:/purchasing/orders/" + purchasing.createSupplyOrder(supplierId);
    }

    @GetMapping("/purchasing/orders/{id}")
    public String show(@PathVariable long id, Model model) {
        SupplyOrder order = purchasing.supplyOrder(id);
        Map<String, String> names = names(purchasing.suppliers());
        model.addAttribute("order", order);
        model.addAttribute("supplierName", names.getOrDefault(order.supplierId(), order.supplierId()));
        model.addAttribute("isDraft", order.status() == SupplyOrderStatus.DRAFT);
        model.addAttribute("isSent", order.status() == SupplyOrderStatus.SENT);
        if (order.status() == SupplyOrderStatus.DRAFT) {
            model.addAttribute("products", purchasing.supplierProducts(order.supplierId()));
        }
        Delivery delivery = purchasing.deliveryOfSupplyOrder(id).orElse(null);
        model.addAttribute("delivery", delivery);
        return "purchasing/order";
    }

    @PostMapping("/purchasing/orders/{id}/lines")
    public String addLine(@PathVariable long id, @RequestParam String productId, @RequestParam String quantity,
                          RedirectAttributes redirect) {
        purchasing.addLine(id, productId, Parse.quantity(quantity));
        return done(id, redirect, "Строка добавлена");
    }

    @PostMapping("/purchasing/orders/{id}/lines/{lineNo}/quantity")
    public String changeLine(@PathVariable long id, @PathVariable int lineNo, @RequestParam String quantity,
                             RedirectAttributes redirect) {
        purchasing.changeLine(id, lineNo, Parse.quantity(quantity));
        return done(id, redirect, "Количество изменено");
    }

    @PostMapping("/purchasing/orders/{id}/lines/{lineNo}/remove")
    public String removeLine(@PathVariable long id, @PathVariable int lineNo, RedirectAttributes redirect) {
        purchasing.removeLine(id, lineNo);
        return done(id, redirect, "Строка удалена");
    }

    @PostMapping("/purchasing/orders/{id}/send")
    public String send(@PathVariable long id, RedirectAttributes redirect) {
        purchasing.sendSupplyOrder(id);
        return done(id, redirect, "Заказ отправлен поставщику, создана ожидаемая поставка");
    }

    @PostMapping("/purchasing/orders/{id}/confirm")
    public String confirm(@PathVariable long id,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expectedDate,
                          RedirectAttributes redirect) {
        purchasing.confirmBySupplier(id, expectedDate);
        return done(id, redirect, "Поставщик подтвердил заказ");
    }

    @PostMapping("/purchasing/orders/{id}/reject")
    public String reject(@PathVariable long id, @RequestParam String reason, RedirectAttributes redirect) {
        purchasing.rejectBySupplier(id, reason);
        return done(id, redirect, "Поставщик отказал, ожидаемая поставка отменена");
    }

    private String done(long id, RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashOk", message);
        return "redirect:/purchasing/orders/" + id;
    }

    private static Map<String, String> names(List<SupplierCatalog.Supplier> suppliers) {
        return suppliers.stream().collect(Collectors.toMap(SupplierCatalog.Supplier::id,
                SupplierCatalog.Supplier::name, (a, b) -> a, java.util.LinkedHashMap::new));
    }
}
