package ru.fastfood.orders.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.application.port.MenuCatalog;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.CustomerOrderStatus;
import ru.fastfood.orders.domain.MenuItemSnapshot;
import ru.fastfood.shared.application.DomainEventPublisher;
import ru.fastfood.shared.application.NotFound;

/**
 * Прикладной сервис контекста Orders: обработчики команд заказа посетителя.
 * Каждый метод — одна транзакция: загрузить агрегат, выполнить команду,
 * сохранить, опубликовать события.
 */
@Service
@Transactional
public class CustomerOrderService {

    private final CustomerOrderRepository orders;
    private final MenuCatalog menu;
    private final DomainEventPublisher events;
    private final Clock clock;

    public CustomerOrderService(CustomerOrderRepository orders, MenuCatalog menu,
                                DomainEventPublisher events, Clock clock) {
        this.orders = orders;
        this.menu = menu;
        this.events = events;
        this.clock = clock;
    }

    public long createDraft() {
        CustomerOrder order = CustomerOrder.createDraft(orders.nextId(), now());
        orders.save(order);
        events.publish(order.pullEvents());
        return order.id();
    }

    public void addItem(long orderId, long menuItemId, int quantity) {
        MenuItemSnapshot item = menu.find(menuItemId)
                .orElseThrow(() -> new NotFound("Блюдо №" + menuItemId + " не найдено в меню"));
        execute(orderId, order -> order.addItem(item, quantity, now()));
    }

    public void changeItemQuantity(long orderId, int lineNo, int quantity) {
        execute(orderId, order -> order.changeItemQuantity(lineNo, quantity, now()));
    }

    public void removeItem(long orderId, int lineNo) {
        execute(orderId, order -> order.removeItem(lineNo, now()));
    }

    public void place(long orderId) {
        execute(orderId, order -> order.place(now()));
    }

    public void startCooking(long orderId) {
        execute(orderId, order -> order.startCooking(now()));
    }

    public void markDishPrepared(long orderId, int lineNo) {
        execute(orderId, order -> order.markDishPrepared(lineNo, now()));
    }

    public void complete(long orderId) {
        execute(orderId, order -> order.complete(now()));
    }

    public void cancel(long orderId) {
        execute(orderId, order -> order.cancel(now()));
    }

    @Transactional(readOnly = true)
    public CustomerOrder get(long orderId) {
        return load(orderId);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> kitchenBoard() {
        return orders.findByStatuses(List.of(
                CustomerOrderStatus.PLACED, CustomerOrderStatus.COOKING, CustomerOrderStatus.READY));
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> recent() {
        return orders.findRecent(50);
    }

    @Transactional(readOnly = true)
    public List<MenuItemSnapshot> menu() {
        return menu.availableItems();
    }

    private void execute(long orderId, Consumer<CustomerOrder> command) {
        CustomerOrder order = load(orderId);
        command.accept(order);
        orders.save(order);
        events.publish(order.pullEvents());
    }

    private CustomerOrder load(long orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new NotFound("Заказ №" + orderId + " не найден"));
    }

    private Instant now() {
        return clock.instant();
    }
}
