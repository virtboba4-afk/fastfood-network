package ru.fastfood.purchasing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.fastfood.purchasing.api.ProductsAccepted;
import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Бизнес-правила закупки и приёмки поставки. */
class DeliveryTest {

    static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

    Delivery delivery;

    @BeforeEach
    void arrived() {
        delivery = Delivery.schedule(7, 3, "FRESH", List.of(
                new SupplyLine("TOMATO", "Томаты", "кг", new BigDecimal("5")),
                new SupplyLine("POTATO", "Картофель", "кг", new BigDecimal("20"))), NOW);
        delivery.registerDispatch(SupplyOrderStatus.CONFIRMED, NOW);
        delivery.registerArrival(NOW);
    }

    @Test
    void acceptanceRequiresCheck() {
        assertThatThrownBy(() -> delivery.acceptProducts(NOW)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void wholeDeliveryIsAcceptedWithReceiptKeysPerLine() {
        delivery.checkProducts(true, List.of(new LineInspection(1, TODAY.plusDays(5)),
                new LineInspection(2, TODAY.plusDays(20))), null, TODAY, NOW);
        delivery.acceptProducts(NOW);

        ProductsAccepted event = (ProductsAccepted) delivery.pullEvents().getLast();
        assertThat(event.lines()).extracting(ProductsAccepted.AcceptedLine::receiptKey)
                .containsExactly("delivery-7/line-1", "delivery-7/line-2");
    }

    @Test
    void expiredProductCannotPassCheck() {
        assertThatThrownBy(() -> delivery.checkProducts(true, List.of(new LineInspection(1, TODAY.minusDays(1)),
                new LineInspection(2, TODAY.plusDays(20))), null, TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class)
                .hasMessageContaining("просрочен");
        assertThat(delivery.status()).isEqualTo(DeliveryStatus.ARRIVED);
    }

    @Test
    void failedCheckAllowsOnlyRejection() {
        delivery.checkProducts(false, List.of(), "брак", TODAY, NOW);
        assertThatThrownBy(() -> delivery.acceptProducts(NOW)).isInstanceOf(BusinessRuleViolation.class);
        delivery.rejectProducts("брак", NOW);
        assertThat(delivery.status()).isEqualTo(DeliveryStatus.REJECTED);
    }

    @Test
    void dispatchOnlyForConfirmedOrder() {
        Delivery expected = Delivery.schedule(8, 4, "FRESH",
                List.of(new SupplyLine("TOMATO", "Томаты", "кг", BigDecimal.ONE)), NOW);
        assertThatThrownBy(() -> expected.registerDispatch(SupplyOrderStatus.SENT, NOW))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void expectedDeliveryCanBeCancelledOnlyBeforeDispatch() {
        assertThatThrownBy(() -> delivery.cancelExpected(NOW)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void supplyOrderMustBeNonEmptyAndEditableOnlyInDraft() {
        SupplyOrder order = SupplyOrder.create(1, "FRESH", NOW);
        assertThatThrownBy(() -> order.markSent(NOW)).isInstanceOf(BusinessRuleViolation.class);

        order.addLine(new SupplierProduct("FRESH", "TOMATO", "Томаты", "кг"), Quantity.of(3));
        assertThatThrownBy(() -> order.addLine(new SupplierProduct("FRESH", "TOMATO", "Томаты", "кг"), Quantity.ZERO))
                .isInstanceOf(BusinessRuleViolation.class);
        order.markSent(NOW);
        assertThatThrownBy(() -> order.changeLine(1, Quantity.of(5))).isInstanceOf(BusinessRuleViolation.class);
    }
}
