package ru.fastfood.purchasing;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.purchasing.adapter.readmodel.ReplenishmentNeeds;
import ru.fastfood.purchasing.adapter.supplier.SupplierOutageSwitch;
import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.domain.DeliveryStatus;
import ru.fastfood.purchasing.domain.LineInspection;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;
import ru.fastfood.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Взаимодействие Purchasing и Inventory: приёмка с оприходованием, отклонение с возвратом, пополнение. */
class SupplyAndReceiptIT extends IntegrationTest {

    @Autowired PurchasingService purchasing;
    @Autowired InventoryService inventory;
    @Autowired ReplenishmentNeeds needs;
    @Autowired SupplierOutageSwitch supplierOutage;
    @Autowired JdbcClient jdbc;
    @Autowired Clock clock;

    @AfterEach
    void restore() {
        supplierOutage.set(false);
    }

    @Test
    void acceptedDeliveryIsReceivedIntoInventory() {
        Quantity before = inventory.get("TOMATO").bookQuantity();
        long deliveryId = arrivedDelivery("FRESH", "TOMATO", "5");

        purchasing.checkProducts(deliveryId, true, List.of(new LineInspection(1, today().plusDays(7))), "ок");
        purchasing.acceptProducts(deliveryId);

        assertThat(purchasing.delivery(deliveryId).status()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(inventory.get("TOMATO").bookQuantity()).isEqualTo(before.plus(Quantity.of(5)));
        assertThat(inventory.get("TOMATO").hasReceipt("delivery-" + deliveryId + "/line-1")).isTrue();
    }

    @Test
    void repeatedAcceptanceDoesNotDoubleStock() {
        long deliveryId = arrivedDelivery("FRESH", "TOMATO", "2");
        purchasing.checkProducts(deliveryId, true, List.of(new LineInspection(1, today().plusDays(7))), null);
        purchasing.acceptProducts(deliveryId);
        Quantity afterFirst = inventory.get("TOMATO").bookQuantity();

        assertThatThrownBy(() -> purchasing.acceptProducts(deliveryId)).isInstanceOf(BusinessRuleViolation.class);
        // повторная обработка той же строки поставки на стороне Inventory
        boolean received = inventory.receiveStock("TOMATO", "delivery-" + deliveryId + "/line-1",
                Quantity.of(2), today().plusDays(7));

        assertThat(received).isFalse();
        assertThat(inventory.get("TOMATO").bookQuantity()).isEqualTo(afterFirst);
    }

    @Test
    void rejectedDeliveryDoesNotIncreaseStockAndIsReturned() {
        Quantity before = inventory.get("POTATO").bookQuantity();
        long deliveryId = arrivedDelivery("FRESH", "POTATO", "20");

        purchasing.checkProducts(deliveryId, false, List.of(), "гниль в двух мешках");
        assertThatThrownBy(() -> purchasing.acceptProducts(deliveryId)).isInstanceOf(BusinessRuleViolation.class);
        purchasing.rejectProducts(deliveryId, "гниль в двух мешках");

        assertThat(purchasing.delivery(deliveryId).status())
                .as("политика «после отклонения оформить возврат»")
                .isEqualTo(DeliveryStatus.RETURN_REQUESTED);
        purchasing.confirmReturn(deliveryId);
        assertThat(purchasing.delivery(deliveryId).status()).isEqualTo(DeliveryStatus.RETURNED);
        assertThat(inventory.get("POTATO").bookQuantity()).isEqualTo(before);
    }

    @Test
    void supplierRefusalCancelsExpectedDelivery() {
        long orderId = sentOrder("MEATCO", "CHICKEN", "3");
        long deliveryId = deliveryOf(orderId);
        assertThat(purchasing.delivery(deliveryId).status()).isEqualTo(DeliveryStatus.EXPECTED);

        purchasing.rejectBySupplier(orderId, "нет в наличии");

        assertThat(purchasing.supplyOrder(orderId).status()).isEqualTo(SupplyOrderStatus.REJECTED);
        assertThat(purchasing.delivery(deliveryId).status()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    @Test
    void dispatchRequiresConfirmedSupplyOrder() {
        long orderId = sentOrder("MEATCO", "CHICKEN", "3");
        assertThatThrownBy(() -> purchasing.registerDispatch(deliveryOf(orderId)))
                .isInstanceOf(BusinessRuleViolation.class)
                .hasMessageContaining("подтверждённой закупки");
    }

    @Test
    void failedSendKeepsDraftAndRetryUsesSameKey() {
        long orderId = purchasing.createSupplyOrder("BAKERY");
        purchasing.addLine(orderId, "BUN", Quantity.of(100));

        supplierOutage.set(true);
        assertThatThrownBy(() -> purchasing.sendSupplyOrder(orderId))
                .isInstanceOf(SupplierGateway.SupplierUnavailable.class);
        assertThat(purchasing.supplyOrder(orderId).status()).isEqualTo(SupplyOrderStatus.DRAFT);

        supplierOutage.set(false);
        purchasing.sendSupplyOrder(orderId);
        assertThat(purchasing.supplyOrder(orderId).status()).isEqualTo(SupplyOrderStatus.SENT);
        assertThat(jdbc.sql("select count(*) from supplier_inbox where submission_key = :k")
                .param("k", "supply-order-" + orderId).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void criticalStockInformsManagerAndSendingOrderResolvesNeed() {
        // сыр: 2,5 кг при пороге 2 кг; расход 1 кг опускает ниже порога
        inventory.consume("CHEESE", Quantity.of(1));
        assertThat(needs.open()).anyMatch(n -> n.productId().equals("CHEESE"));

        sentOrder("MEATCO", "CHEESE", "5");
        assertThat(needs.open()).noneMatch(n -> n.productId().equals("CHEESE"));
    }

    private long arrivedDelivery(String supplier, String product, String qty) {
        long orderId = sentOrder(supplier, product, qty);
        purchasing.confirmBySupplier(orderId, today().plusDays(1));
        long deliveryId = deliveryOf(orderId);
        purchasing.registerDispatch(deliveryId);
        purchasing.registerArrival(deliveryId);
        return deliveryId;
    }

    private long sentOrder(String supplier, String product, String qty) {
        long orderId = purchasing.createSupplyOrder(supplier);
        purchasing.addLine(orderId, product, Quantity.of(qty));
        purchasing.sendSupplyOrder(orderId);
        return orderId;
    }

    private long deliveryOf(long orderId) {
        return jdbc.sql("select id from delivery where supply_order_id = :id").param("id", orderId)
                .query(Long.class).single();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
