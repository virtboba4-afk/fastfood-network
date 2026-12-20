package ru.fastfood.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.analytics.adapter.clickhouse.ClickHouseCompletedOrdersStore;
import ru.fastfood.analytics.adapter.clickhouse.ClickHouseOutageSwitch;
import ru.fastfood.purchasing.adapter.supplier.SupplierOutageSwitch;
import ru.fastfood.shared.infrastructure.DemoClock;
import ru.fastfood.shared.outbox.OutboxMonitor;
import ru.fastfood.shared.outbox.OutboxRelay;

/** Страница «Система»: состояние outbox, имитация сбоев, часы ресторана. */
@Controller
public class SystemController {

    private final OutboxMonitor monitor;
    private final OutboxRelay relay;
    private final ClickHouseOutageSwitch clickHouse;
    private final ClickHouseCompletedOrdersStore clickHouseStore;
    private final SupplierOutageSwitch supplier;
    private final DemoClock clock;

    public SystemController(OutboxMonitor monitor, OutboxRelay relay, ClickHouseOutageSwitch clickHouse,
                            ClickHouseCompletedOrdersStore clickHouseStore, SupplierOutageSwitch supplier,
                            DemoClock clock) {
        this.monitor = monitor;
        this.relay = relay;
        this.clickHouse = clickHouse;
        this.clickHouseStore = clickHouseStore;
        this.supplier = supplier;
        this.clock = clock;
    }

    @GetMapping("/system")
    public String page(Model model) {
        model.addAttribute("outbox", monitor.status());
        model.addAttribute("clickHouseDown", clickHouse.isDown());
        model.addAttribute("supplierDown", supplier.isDown());
        return "system";
    }

    @PostMapping("/system/relay")
    public String relayNow(RedirectAttributes redirect) {
        int delivered = relay.relay();
        redirect.addFlashAttribute("flashOk", "Доставлено сообщений: " + delivered);
        return "redirect:/system";
    }

    @PostMapping("/system/requeue")
    public String requeue(RedirectAttributes redirect) {
        int n = monitor.requeueLastProcessed(5);
        redirect.addFlashAttribute("flashOk", "Возвращено в очередь сообщений: " + n);
        return "redirect:/system";
    }

    /** Имитация потери данных ClickHouse и перестроение модели чтения повторной доставкой из outbox. */
    @PostMapping("/system/rebuild-analytics")
    public String rebuildAnalytics(RedirectAttributes redirect) throws java.sql.SQLException {
        clickHouseStore.truncate();
        int requeued = monitor.requeueAll("CustomerOrderCompleted");
        int delivered = 0;
        int step;
        while ((step = relay.relay()) > 0) {
            delivered += step;
        }
        redirect.addFlashAttribute("flashOk", "Модель чтения очищена и перестроена: в очередь возвращено "
                + requeued + " сообщ., доставлено " + delivered);
        return "redirect:/system";
    }

    @PostMapping("/system/clickhouse-outage")
    public String clickHouse(@RequestParam boolean down, RedirectAttributes redirect) {
        clickHouse.set(down);
        redirect.addFlashAttribute("flashOk", down ? "Сбой ClickHouse включён" : "Сбой ClickHouse выключен");
        return "redirect:/system";
    }

    @PostMapping("/system/supplier-outage")
    public String supplier(@RequestParam boolean down, RedirectAttributes redirect) {
        supplier.set(down);
        redirect.addFlashAttribute("flashOk",
                down ? "Поставщик недоступен (имитация)" : "Поставщик снова доступен");
        return "redirect:/system";
    }

    @PostMapping("/system/shift-day")
    public String shift(RedirectAttributes redirect) {
        clock.shiftDays(1);
        redirect.addFlashAttribute("flashOk", "Дата ресторана сдвинута на +1 день");
        return "redirect:/system";
    }

    @PostMapping("/system/reset-date")
    public String resetDate(RedirectAttributes redirect) {
        clock.reset();
        redirect.addFlashAttribute("flashOk", "Дата ресторана сброшена");
        return "redirect:/system";
    }
}
