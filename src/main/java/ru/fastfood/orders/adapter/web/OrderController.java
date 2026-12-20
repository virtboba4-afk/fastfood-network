package ru.fastfood.orders.adapter.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.orders.application.CustomerOrderService;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.CustomerOrderStatus;

/** Касса: заказы посетителей. */
@Controller
public class OrderController {

    private final CustomerOrderService orders;

    public OrderController(CustomerOrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    public String list(Model model) {
        model.addAttribute("orders", orders.recent());
        return "orders/list";
    }

    @PostMapping("/orders")
    public String create() {
        return "redirect:/orders/" + orders.createDraft();
    }

    @GetMapping("/orders/{id}")
    public String show(@PathVariable long id, Model model) {
        CustomerOrder order = orders.get(id);
        model.addAttribute("order", order);
        model.addAttribute("isDraft", order.status() == CustomerOrderStatus.DRAFT);
        model.addAttribute("canCancel", order.status() != CustomerOrderStatus.COMPLETED
                && order.status() != CustomerOrderStatus.CANCELLED);
        model.addAttribute("canComplete", order.status() == CustomerOrderStatus.COOKING
                || order.status() == CustomerOrderStatus.READY);
        if (order.status() == CustomerOrderStatus.DRAFT) {
            model.addAttribute("menu", orders.menu());
        }
        return "orders/show";
    }

    @PostMapping("/orders/{id}/items")
    public String addItem(@PathVariable long id, @RequestParam long menuItemId, @RequestParam int quantity,
                          RedirectAttributes redirect) {
        orders.addItem(id, menuItemId, quantity);
        return done(id, redirect, "Позиция добавлена");
    }

    @PostMapping("/orders/{id}/items/{lineNo}/quantity")
    public String changeQuantity(@PathVariable long id, @PathVariable int lineNo, @RequestParam int quantity,
                                 RedirectAttributes redirect) {
        orders.changeItemQuantity(id, lineNo, quantity);
        return done(id, redirect, "Количество изменено");
    }

    @PostMapping("/orders/{id}/items/{lineNo}/remove")
    public String removeItem(@PathVariable long id, @PathVariable int lineNo, RedirectAttributes redirect) {
        orders.removeItem(id, lineNo);
        return done(id, redirect, "Позиция удалена");
    }

    @PostMapping("/orders/{id}/place")
    public String place(@PathVariable long id, RedirectAttributes redirect) {
        orders.place(id);
        return done(id, redirect, "Заказ передан на кухню");
    }

    @PostMapping("/orders/{id}/complete")
    public String complete(@PathVariable long id, RedirectAttributes redirect) {
        orders.complete(id);
        return done(id, redirect, "Заказ выдан посетителю");
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable long id, RedirectAttributes redirect) {
        orders.cancel(id);
        return done(id, redirect, "Заказ отменён");
    }

    private String done(long id, RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashOk", message);
        return "redirect:/orders/" + id;
    }
}
