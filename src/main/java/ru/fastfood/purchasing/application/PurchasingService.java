package ru.fastfood.purchasing.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.purchasing.application.port.DeliveryRepository;
import ru.fastfood.purchasing.application.port.SupplierCatalog;
import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.application.port.SupplyOrderRepository;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.LineInspection;
import ru.fastfood.purchasing.domain.SupplierProduct;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.shared.application.DomainEventPublisher;
import ru.fastfood.shared.application.NotFound;
import ru.fastfood.shared.domain.Quantity;

/** Прикладной сервис Purchasing: обработчики команд закупки и поставки. */
@Service
@Transactional
public class PurchasingService {

    private final SupplyOrderRepository supplyOrders;
    private final DeliveryRepository deliveries;
    private final SupplierCatalog catalog;
    private final SupplierGateway gateway;
    private final DomainEventPublisher events;
    private final Clock clock;

    public PurchasingService(SupplyOrderRepository supplyOrders, DeliveryRepository deliveries,
                             SupplierCatalog catalog, SupplierGateway gateway, DomainEventPublisher events,
                             Clock clock) {
        this.supplyOrders = supplyOrders;
        this.deliveries = deliveries;
        this.catalog = catalog;
        this.gateway = gateway;
        this.events = events;
        this.clock = clock;
    }

    /** CreateSupplyOrder. */
    public long createSupplyOrder(String supplierId) {
        catalog.supplier(supplierId).orElseThrow(() -> new NotFound("Поставщик «" + supplierId + "» не найден"));
        SupplyOrder order = SupplyOrder.create(supplyOrders.nextId(), supplierId, now());
        saveOrder(order);
        return order.id();
    }

    public void addLine(long supplyOrderId, String productId, Quantity quantity) {
        SupplyOrder order = loadOrder(supplyOrderId);
        SupplierProduct product = catalog.product(order.supplierId(), productId)
                .orElseThrow(() -> new NotFound("Поставщик не поставляет «" + productId + "»"));
        order.addLine(product, quantity);
        saveOrder(order);
    }

    public void changeLine(long supplyOrderId, int lineNo, Quantity quantity) {
        executeOrder(supplyOrderId, o -> o.changeLine(lineNo, quantity));
    }

    public void removeLine(long supplyOrderId, int lineNo) {
        executeOrder(supplyOrderId, o -> o.removeLine(lineNo));
    }

    /**
     * SendSupplyOrder. Сначала заказ передаётся поставщику, и только потом фиксируется SENT.
     * Если система поставщика недоступна, транзакция откатывается и заказ остаётся черновиком;
     * повторная отправка идёт с тем же ключом идемпотентности.
     */
    public void sendSupplyOrder(long supplyOrderId) {
        SupplyOrder order = loadOrder(supplyOrderId);
        order.ensureCanBeSent();
        gateway.submit(order.submissionKey(), order.supplierId(), order.lines().stream()
                .map(l -> new SupplyLine(l.productId(), l.productName(), l.unit(), l.quantity().value()))
                .toList());
        order.markSent(now());
        saveOrder(order);
    }

    /** RegisterSupplierResponse: подтверждение. */
    public void confirmBySupplier(long supplyOrderId, LocalDate expectedDate) {
        executeOrder(supplyOrderId, o -> o.confirm(expectedDate, now()));
    }

    /** RegisterSupplierResponse: отказ. */
    public void rejectBySupplier(long supplyOrderId, String reason) {
        executeOrder(supplyOrderId, o -> o.reject(reason, now()));
    }

    /** ScheduleDelivery (вызывается политикой после SupplyOrderSent). */
    public void scheduleDelivery(long supplyOrderId, String supplierId, List<SupplyLine> lines) {
        if (deliveries.findBySupplyOrderId(supplyOrderId).isPresent()) {
            return; // ожидание уже создано
        }
        saveDelivery(Delivery.schedule(deliveries.nextId(), supplyOrderId, supplierId, lines, now()));
    }

    /** CancelExpectedDelivery (вызывается политикой после SupplyOrderRejected). */
    public void cancelExpectedDelivery(long supplyOrderId) {
        deliveries.findBySupplyOrderId(supplyOrderId).ifPresent(d -> {
            d.cancelExpected(now());
            saveDelivery(d);
        });
    }

    public void registerDispatch(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.registerDispatch(loadOrder(delivery.supplyOrderId()).status(), now());
        saveDelivery(delivery);
    }

    public void registerArrival(long deliveryId) {
        executeDelivery(deliveryId, d -> d.registerArrival(now()));
    }

    public void checkProducts(long deliveryId, boolean passed, List<LineInspection> inspections, String note) {
        executeDelivery(deliveryId, d -> d.checkProducts(passed, inspections, note, LocalDate.now(clock), now()));
    }

    /** AcceptProducts. В той же транзакции политика оприходует продукцию в Inventory. */
    public void acceptProducts(long deliveryId) {
        executeDelivery(deliveryId, d -> d.acceptProducts(now()));
    }

    public void rejectProducts(long deliveryId, String reason) {
        executeDelivery(deliveryId, d -> d.rejectProducts(reason, now()));
    }

    /** RequestReturn (вызывается политикой после ProductsRejected). */
    public void requestReturn(long deliveryId) {
        executeDelivery(deliveryId, d -> d.requestReturn(now()));
    }

    public void confirmReturn(long deliveryId) {
        executeDelivery(deliveryId, d -> d.confirmReturn(now()));
    }

    @Transactional(readOnly = true)
    public SupplyOrder supplyOrder(long id) {
        return loadOrder(id);
    }

    @Transactional(readOnly = true)
    public List<SupplyOrder> recentSupplyOrders() {
        return supplyOrders.findRecent(50);
    }

    @Transactional(readOnly = true)
    public Delivery delivery(long id) {
        return loadDelivery(id);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<Delivery> deliveryOfSupplyOrder(long supplyOrderId) {
        return deliveries.findBySupplyOrderId(supplyOrderId);
    }

    @Transactional(readOnly = true)
    public List<Delivery> recentDeliveries() {
        return deliveries.findRecent(50);
    }

    @Transactional(readOnly = true)
    public List<SupplierCatalog.Supplier> suppliers() {
        return catalog.suppliers();
    }

    @Transactional(readOnly = true)
    public List<SupplierProduct> supplierProducts(String supplierId) {
        return catalog.productsOf(supplierId);
    }

    private void executeOrder(long id, Consumer<SupplyOrder> command) {
        SupplyOrder order = loadOrder(id);
        command.accept(order);
        saveOrder(order);
    }

    private void executeDelivery(long id, Consumer<Delivery> command) {
        Delivery delivery = loadDelivery(id);
        command.accept(delivery);
        saveDelivery(delivery);
    }

    private void saveOrder(SupplyOrder order) {
        supplyOrders.save(order);
        events.publish(order.pullEvents());
    }

    private void saveDelivery(Delivery delivery) {
        deliveries.save(delivery);
        events.publish(delivery.pullEvents());
    }

    private SupplyOrder loadOrder(long id) {
        return supplyOrders.findById(id).orElseThrow(() -> new NotFound("Заказ поставщику №" + id + " не найден"));
    }

    private Delivery loadDelivery(long id) {
        return deliveries.findById(id).orElseThrow(() -> new NotFound("Поставка №" + id + " не найдена"));
    }

    private Instant now() {
        return clock.instant();
    }
}
