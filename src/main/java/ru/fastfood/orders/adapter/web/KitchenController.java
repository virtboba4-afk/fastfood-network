package ru.fastfood.orders.adapter.web;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.orders.application.CustomerOrderService;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.CustomerOrderStatus;

/** Кухонная доска повара. */
@Controller
public class KitchenController {

    private final CustomerOrderService orders;

    public KitchenController(CustomerOrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/kitchen")
    public String board(Model model) {
        List<CustomerOrder> all = orders.kitchenBoard();
        model.addAttribute("placed", byStatus(all, CustomerOrderStatus.PLACED));
        model.addAttribute("cooking", byStatus(all, CustomerOrderStatus.COOKING));
        model.addAttribute("ready", byStatus(all, CustomerOrderStatus.READY));
        return "kitchen";
    }

    @PostMapping("/kitchen/{id}/start")
    public String start(@PathVariable long id, RedirectAttributes redirect) {
        orders.startCooking(id);
        redirect.addFlashAttribute("flashOk", "Заказ №" + id + ": приготовление начато");
        return "redirect:/kitchen";
    }

    @PostMapping("/kitchen/{id}/lines/{lineNo}/prepared")
    public String prepared(@PathVariable long id, @PathVariable int lineNo, RedirectAttributes redirect) {
        orders.markDishPrepared(id, lineNo);
        redirect.addFlashAttribute("flashOk", "Заказ №" + id + ": позиция " + lineNo + " готова");
        return "redirect:/kitchen";
    }

    private static List<CustomerOrder> byStatus(List<CustomerOrder> all, CustomerOrderStatus status) {
        return all.stream().filter(o -> o.status() == status).toList();
    }
}
