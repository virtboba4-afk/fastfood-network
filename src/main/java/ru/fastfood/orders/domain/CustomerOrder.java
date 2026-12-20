package ru.fastfood.orders.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import ru.fastfood.orders.api.CustomerOrderCancelled;
import ru.fastfood.orders.api.CustomerOrderCompleted;
import ru.fastfood.orders.api.CustomerOrderPlaced;
import ru.fastfood.orders.api.CookingStarted;
import ru.fastfood.orders.api.CustomerOrderReady;
import ru.fastfood.orders.api.OrderDraftCreated;
import ru.fastfood.orders.api.OrderItemAdded;
import ru.fastfood.orders.api.OrderItemChanged;
import ru.fastfood.orders.api.OrderItemRemoved;
import ru.fastfood.orders.api.DishPrepared;
import ru.fastfood.shared.domain.AggregateRoot;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Money;

import static ru.fastfood.orders.domain.CustomerOrderStatus.CANCELLED;
import static ru.fastfood.orders.domain.CustomerOrderStatus.COMPLETED;
import static ru.fastfood.orders.domain.CustomerOrderStatus.DRAFT;
import static ru.fastfood.orders.domain.CustomerOrderStatus.COOKING;
import static ru.fastfood.orders.domain.CustomerOrderStatus.PLACED;
import static ru.fastfood.orders.domain.CustomerOrderStatus.READY;

/**
 * Корень агрегата «Заказ посетителя».
 *
 * <p>Инварианты:
 * <ul>
 *   <li>состав меняется только в DRAFT;</li>
 *   <li>на кухню передаётся только непустой заказ, название и цена позиций при этом фиксированы;</li>
 *   <li>готовность отмечается по каждой позиции; заказ готов, когда готовы все позиции;</li>
 *   <li>выдать можно только готовый заказ;</li>
 *   <li>отменить можно только до начала приготовления (DRAFT или PLACED).</li>
 * </ul>
 */
public class CustomerOrder extends AggregateRoot {

    private final long id;
    private CustomerOrderStatus status;
    private final List<OrderLine> lines;
    private final List<StatusChange> history;
    private final Instant createdAt;

    private CustomerOrder(long id, CustomerOrderStatus status, List<OrderLine> lines,
                          List<StatusChange> history, Instant createdAt, long version) {
        super(version);
        this.id = id;
        this.status = status;
        this.lines = new ArrayList<>(lines);
        this.history = new ArrayList<>(history);
        this.createdAt = createdAt;
    }

    public static CustomerOrder createDraft(long id, Instant now) {
        CustomerOrder order = new CustomerOrder(id, DRAFT, List.of(), List.of(), now, 0);
        order.history.add(new StatusChange(DRAFT, now));
        order.raise(new OrderDraftCreated(id, now));
        return order;
    }

    public static CustomerOrder restore(long id, CustomerOrderStatus status, List<OrderLine> lines,
                                        List<StatusChange> history, Instant createdAt, long version) {
        return new CustomerOrder(id, status, lines, history, createdAt, version);
    }

    public void addItem(MenuItemSnapshot item, int quantity, Instant now) {
        requireDraft();
        require(item.available(), "Блюдо «" + item.name() + "» сейчас недоступно");
        Optional<OrderLine> existing = lines.stream()
                .filter(l -> l.menuItemId() == item.menuItemId())
                .findFirst();
        if (existing.isPresent()) {
            OrderLine line = existing.get();
            line.changeQuantity(line.quantity() + quantity);
            raise(new OrderItemChanged(id, line.lineNo(), line.quantity(), now));
        } else {
            OrderLine line = new OrderLine(nextLineNo(), item.menuItemId(), item.name(), item.price(), quantity, false);
            lines.add(line);
            raise(new OrderItemAdded(id, line.lineNo(), item.menuItemId(), quantity, now));
        }
    }

    public void changeItemQuantity(int lineNo, int quantity, Instant now) {
        requireDraft();
        line(lineNo).changeQuantity(quantity);
        raise(new OrderItemChanged(id, lineNo, quantity, now));
    }

    public void removeItem(int lineNo, Instant now) {
        requireDraft();
        lines.remove(line(lineNo));
        raise(new OrderItemRemoved(id, lineNo, now));
    }

    /** Оформить заказ и передать на кухню. */
    public void place(Instant now) {
        requireDraft();
        require(!lines.isEmpty(), "Нельзя передать на кухню пустой заказ");
        changeStatus(PLACED, now);
        raise(new CustomerOrderPlaced(id, now));
    }

    /** Кухня начинает готовить заказ. */
    public void startCooking(Instant now) {
        require(status == PLACED,
                "Начать приготовление можно только для заказа, переданного на кухню (сейчас: " + status.title() + ")");
        changeStatus(COOKING, now);
        raise(new CookingStarted(id, now));
    }

    /** Отметить готовность одной позиции. Когда готовы все — заказ готов к выдаче. */
    public void markDishPrepared(int lineNo, Instant now) {
        require(status == COOKING,
                "Отмечать готовность позиций можно только во время приготовления (сейчас: " + status.title() + ")");
        line(lineNo).markReady();
        raise(new DishPrepared(id, lineNo, now));
        if (lines.stream().allMatch(OrderLine::ready)) {
            changeStatus(READY, now);
            raise(new CustomerOrderReady(id, now));
        }
    }

    /** Выдать заказ посетителю. */
    public void complete(Instant now) {
        require(status == READY, "Выдать можно только готовый заказ (сейчас: " + status.title() + ")");
        changeStatus(COMPLETED, now);
        raise(new CustomerOrderCompleted(id, now, total().amount(), itemsCount()));
    }

    /** Отменить заказ. Допустимо только до начала приготовления. */
    public void cancel(Instant now) {
        if (status == COOKING || status == READY) {
            throw new BusinessRuleViolation("Заказ нельзя отменить после начала приготовления");
        }
        require(status == DRAFT || status == PLACED,
                "Заказ в состоянии «" + status.title() + "» отменить нельзя");
        changeStatus(CANCELLED, now);
        raise(new CustomerOrderCancelled(id, now));
    }

    private void requireDraft() {
        require(status == DRAFT, "Состав заказа можно менять только в черновике (сейчас: " + status.title() + ")");
    }

    private void changeStatus(CustomerOrderStatus newStatus, Instant at) {
        status = newStatus;
        history.add(new StatusChange(newStatus, at));
    }

    private OrderLine line(int lineNo) {
        return lines.stream()
                .filter(l -> l.lineNo() == lineNo)
                .findFirst()
                .orElseThrow(() -> new BusinessRuleViolation("В заказе нет позиции №" + lineNo));
    }

    private int nextLineNo() {
        return lines.stream().mapToInt(OrderLine::lineNo).max().orElse(0) + 1;
    }

    public Money total() {
        return lines.stream().map(OrderLine::total).reduce(Money.ZERO, Money::plus);
    }

    public int itemsCount() {
        return lines.stream().mapToInt(OrderLine::quantity).sum();
    }

    public long id() {
        return id;
    }

    public CustomerOrderStatus status() {
        return status;
    }

    public List<OrderLine> lines() {
        return Collections.unmodifiableList(lines);
    }

    public List<StatusChange> history() {
        return Collections.unmodifiableList(history);
    }

    public Instant createdAt() {
        return createdAt;
    }
}
