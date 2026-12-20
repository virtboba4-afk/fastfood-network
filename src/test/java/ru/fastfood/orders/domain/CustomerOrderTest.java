package ru.fastfood.orders.domain;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.fastfood.orders.api.CustomerOrderCompleted;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Бизнес-правила заказа посетителя. */
class CustomerOrderTest {

    static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    static final MenuItemSnapshot BURGER = new MenuItemSnapshot(1, "Бургер", Money.of("250"), true);
    static final MenuItemSnapshot COLA = new MenuItemSnapshot(2, "Кола", Money.of("99.90"), true);

    CustomerOrder order;

    @BeforeEach
    void setUp() {
        order = CustomerOrder.createDraft(1, NOW);
    }

    @Test
    void draftCanBeEdited() {
        order.addItem(BURGER, 1, NOW);
        order.addItem(COLA, 2, NOW);
        order.changeItemQuantity(1, 3, NOW);
        order.removeItem(2, NOW);

        assertThat(order.lines()).singleElement().satisfies(l -> assertThat(l.quantity()).isEqualTo(3));
        assertThat(order.total()).isEqualTo(Money.of("750"));
    }

    @Test
    void emptyOrderCannotBePlaced() {
        assertThatThrownBy(() -> order.place(NOW)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void placedOrderCannotBeModified() {
        order.addItem(BURGER, 1, NOW);
        order.place(NOW);
        assertThatThrownBy(() -> order.addItem(COLA, 1, NOW)).isInstanceOf(BusinessRuleViolation.class);
        assertThatThrownBy(() -> order.changeItemQuantity(1, 5, NOW)).isInstanceOf(BusinessRuleViolation.class);
        assertThatThrownBy(() -> order.removeItem(1, NOW)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void orderIsReadyOnlyWhenAllItemsAreReady() {
        // готовность первой позиции не делает готовым весь заказ
        order.addItem(BURGER, 1, NOW);
        order.addItem(COLA, 1, NOW);
        order.place(NOW);
        order.startCooking(NOW);

        order.markDishPrepared(1, NOW);
        assertThat(order.status()).isEqualTo(CustomerOrderStatus.COOKING);
        assertThatThrownBy(() -> order.complete(NOW)).isInstanceOf(BusinessRuleViolation.class);

        order.markDishPrepared(2, NOW);
        assertThat(order.status()).isEqualTo(CustomerOrderStatus.READY);

        order.complete(NOW);
        assertThat(order.status()).isEqualTo(CustomerOrderStatus.COMPLETED);
        assertThat(order.pullEvents()).filteredOn(e -> e instanceof CustomerOrderCompleted)
                .singleElement()
                .satisfies(e -> assertThat(((CustomerOrderCompleted) e).totalAmount())
                        .isEqualByComparingTo("349.90"));
    }

    @Test
    void priceIsFixedWhenItemIsAdded() {
        order.addItem(BURGER, 1, NOW);
        order.place(NOW);
        // меню подорожало — в оформленном заказе цена прежняя
        assertThat(order.lines().getFirst().unitPrice()).isEqualTo(Money.of("250"));
    }

    @Test
    void cancellationAllowedBeforePreparation() {
        order.addItem(BURGER, 1, NOW);
        order.place(NOW);
        order.cancel(NOW);
        assertThat(order.status()).isEqualTo(CustomerOrderStatus.CANCELLED);
    }

    @Test
    void cancellationForbiddenAfterPreparationStarted() {
        order.addItem(BURGER, 1, NOW);
        order.place(NOW);
        order.startCooking(NOW);
        assertThatThrownBy(() -> order.cancel(NOW))
                .isInstanceOf(BusinessRuleViolation.class)
                .hasMessageContaining("после начала приготовления");
        assertThat(order.status()).isEqualTo(CustomerOrderStatus.COOKING);
    }

    @Test
    void unavailableMenuItemCannotBeAdded() {
        MenuItemSnapshot soldOut = new MenuItemSnapshot(3, "Сезонный пирог", Money.of("150"), false);
        assertThatThrownBy(() -> order.addItem(soldOut, 1, NOW)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void historyRecordsEveryTransition() {
        order.addItem(BURGER, 1, NOW);
        order.place(NOW);
        order.startCooking(NOW);
        order.markDishPrepared(1, NOW);
        order.complete(NOW);
        assertThat(order.history()).extracting(StatusChange::status).containsExactly(
                CustomerOrderStatus.DRAFT, CustomerOrderStatus.PLACED, CustomerOrderStatus.COOKING,
                CustomerOrderStatus.READY, CustomerOrderStatus.COMPLETED);
    }
}
