package ru.fastfood.purchasing.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ru.fastfood.purchasing.api.DeliveryArrived;
import ru.fastfood.purchasing.api.DeliveryCancelled;
import ru.fastfood.purchasing.api.DeliveryDispatched;
import ru.fastfood.purchasing.api.DeliveryExpected;
import ru.fastfood.purchasing.api.ProductsAccepted;
import ru.fastfood.purchasing.api.ProductsChecked;
import ru.fastfood.purchasing.api.ProductsRejected;
import ru.fastfood.purchasing.api.ProductsReturned;
import ru.fastfood.purchasing.api.ReturnRequested;
import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.shared.domain.AggregateRoot;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

import static ru.fastfood.purchasing.domain.DeliveryStatus.ACCEPTED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.ARRIVED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.CANCELLED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.CHECKED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.DISPATCHED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.EXPECTED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.REJECTED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.RETURNED;
import static ru.fastfood.purchasing.domain.DeliveryStatus.RETURN_REQUESTED;

/**
 * Корень агрегата «Поставка». Связан с заказом поставщику через supplyOrderId.
 *
 * <p>Инварианты: приёмка — только после проверки прибывшей поставки;
 * принимается или отклоняется вся поставка; повторная приёмка не увеличивает остаток.
 */
public class Delivery extends AggregateRoot {

    private final long id;
    private final long supplyOrderId;
    private final String supplierId;
    private DeliveryStatus status;
    private final List<DeliveryLine> lines;
    private Boolean checkPassed;
    private String note;
    private final Instant createdAt;

    private Delivery(long id, long supplyOrderId, String supplierId, DeliveryStatus status,
                     List<DeliveryLine> lines, Boolean checkPassed, String note, Instant createdAt, long version) {
        super(version);
        this.id = id;
        this.supplyOrderId = supplyOrderId;
        this.supplierId = supplierId;
        this.status = status;
        this.lines = new ArrayList<>(lines);
        this.checkPassed = checkPassed;
        this.note = note;
        this.createdAt = createdAt;
    }

    /** ScheduleDelivery: по правилу «после отправки создать ожидание». */
    public static Delivery schedule(long id, long supplyOrderId, String supplierId, List<SupplyLine> ordered,
                                    Instant now) {
        List<DeliveryLine> lines = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            SupplyLine l = ordered.get(i);
            lines.add(new DeliveryLine(i + 1, l.productId(), l.productName(), l.unit(),
                    new Quantity(l.quantity()), null));
        }
        Delivery delivery = new Delivery(id, supplyOrderId, supplierId, EXPECTED, lines, null, null, now, 0);
        delivery.raise(new DeliveryExpected(id, supplyOrderId, now));
        return delivery;
    }

    public static Delivery restore(long id, long supplyOrderId, String supplierId, DeliveryStatus status,
                                   List<DeliveryLine> lines, Boolean checkPassed, String note, Instant createdAt,
                                   long version) {
        return new Delivery(id, supplyOrderId, supplierId, status, lines, checkPassed, note, createdAt, version);
    }

    /** RegisterDeliveryDispatch: только для подтверждённой поставщиком закупки. */
    public void registerDispatch(SupplyOrderStatus supplyOrderStatus, Instant now) {
        require(status == EXPECTED, "Отгрузку можно зарегистрировать только для ожидаемой поставки (сейчас: "
                + status.title() + ")");
        require(supplyOrderStatus == SupplyOrderStatus.CONFIRMED,
                "Отгрузка регистрируется только для подтверждённой закупки");
        status = DISPATCHED;
        raise(new DeliveryDispatched(id, now));
    }

    /** RegisterDeliveryArrival: факт физического получения. */
    public void registerArrival(Instant now) {
        require(status == DISPATCHED, "Прибытие регистрируется для отгруженной поставки (сейчас: "
                + status.title() + ")");
        status = ARRIVED;
        raise(new DeliveryArrived(id, now));
    }

    /**
     * CheckProducts: проверка прибывшей продукции. Для годной продукции по каждой строке
     * фиксируется срок годности; просроченная продукция годной быть не может.
     */
    public void checkProducts(boolean passed, List<LineInspection> inspections, String note,
                              LocalDate today, Instant now) {
        require(status == ARRIVED, "Проверить можно только прибывшую поставку (сейчас: " + status.title() + ")");
        Map<Integer, LineInspection> byLine = inspections.stream()
                .collect(Collectors.toMap(LineInspection::lineNo, Function.identity(), (a, b) -> b));
        if (passed) {
            for (DeliveryLine line : lines) {
                LineInspection inspection = byLine.get(line.lineNo());
                require(inspection != null && inspection.expiryDate() != null,
                        "Укажите срок годности для «" + line.productName() + "»");
                require(!today.isAfter(inspection.expiryDate()),
                        "«" + line.productName() + "» просрочен (" + inspection.expiryDate()
                                + ") — такую поставку нельзя признать годной");
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            LineInspection inspection = byLine.get(lines.get(i).lineNo());
            if (inspection != null) {
                lines.set(i, lines.get(i).withExpiry(inspection.expiryDate()));
            }
        }
        this.checkPassed = passed;
        this.note = note;
        status = CHECKED;
        raise(new ProductsChecked(id, passed, note, now));
    }

    /** AcceptProducts: принять всю поставку. Только после успешной проверки. */
    public void acceptProducts(Instant now) {
        require(status == CHECKED, "Принять можно только проверенную поставку (сейчас: " + status.title() + ")");
        require(Boolean.TRUE.equals(checkPassed),
                "Проверка выявила несоответствие — поставку можно только отклонить");
        status = ACCEPTED;
        raise(new ProductsAccepted(id, lines.stream()
                .map(l -> new ProductsAccepted.AcceptedLine("delivery-" + id + "/line-" + l.lineNo(),
                        l.productId(), l.quantity().value(), l.expiryDate()))
                .toList(), now));
    }

    /** RejectProducts: отклонить всю поставку после проверки. */
    public void rejectProducts(String reason, Instant now) {
        require(status == CHECKED, "Отклонить можно только проверенную поставку (сейчас: " + status.title() + ")");
        status = REJECTED;
        this.note = reason == null || reason.isBlank() ? note : reason;
        raise(new ProductsRejected(id, this.note, now));
    }

    /** RequestReturn: по правилу «после отклонения оформить возврат». */
    public void requestReturn(Instant now) {
        require(status == REJECTED, "Возврат оформляется только для отклонённой поставки");
        status = RETURN_REQUESTED;
        raise(new ReturnRequested(id, now));
    }

    /** ConfirmReturn: поставщик забрал продукцию. */
    public void confirmReturn(Instant now) {
        require(status == RETURN_REQUESTED, "Подтвердить можно только оформленный возврат");
        status = RETURNED;
        raise(new ProductsReturned(id, now));
    }

    /** CancelExpectedDelivery: по правилу «при отказе отменить ожидание» — только до отгрузки. */
    public void cancelExpected(Instant now) {
        if (status != EXPECTED) {
            throw new BusinessRuleViolation("Отменить можно только ожидаемую поставку до отгрузки (сейчас: "
                    + status.title() + ")");
        }
        status = CANCELLED;
        raise(new DeliveryCancelled(id, supplyOrderId, now));
    }

    public long id() {
        return id;
    }

    public long supplyOrderId() {
        return supplyOrderId;
    }

    public String supplierId() {
        return supplierId;
    }

    public DeliveryStatus status() {
        return status;
    }

    public List<DeliveryLine> lines() {
        return Collections.unmodifiableList(lines);
    }

    public Boolean checkPassed() {
        return checkPassed;
    }

    public String note() {
        return note;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
