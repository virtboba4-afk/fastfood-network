package ru.fastfood.purchasing.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.purchasing.api.SupplyOrderConfirmed;
import ru.fastfood.purchasing.api.SupplyOrderCreated;
import ru.fastfood.purchasing.api.SupplyOrderRejected;
import ru.fastfood.purchasing.api.SupplyOrderSent;
import ru.fastfood.shared.domain.AggregateRoot;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

/**
 * Корень агрегата «Заказ поставщику».
 *
 * <p>Инварианты: заказ непустой, количества положительные,
 * изменения разрешены только в DRAFT; ответ поставщика принимается только на отправленный заказ.
 */
public class SupplyOrder extends AggregateRoot {

    private final long id;
    private final String supplierId;
    private SupplyOrderStatus status;
    private final List<SupplyOrderLine> lines;
    private final Instant createdAt;
    private LocalDate expectedDate;
    private String rejectionReason;

    private SupplyOrder(long id, String supplierId, SupplyOrderStatus status, List<SupplyOrderLine> lines,
                        Instant createdAt, LocalDate expectedDate, String rejectionReason, long version) {
        super(version);
        this.id = id;
        this.supplierId = supplierId;
        this.status = status;
        this.lines = new ArrayList<>(lines);
        this.createdAt = createdAt;
        this.expectedDate = expectedDate;
        this.rejectionReason = rejectionReason;
    }

    /** CreateSupplyOrder. Решение менеджера — закупка не создаётся автоматически. */
    public static SupplyOrder create(long id, String supplierId, Instant now) {
        SupplyOrder order = new SupplyOrder(id, supplierId, SupplyOrderStatus.DRAFT, List.of(), now, null, null, 0);
        order.raise(new SupplyOrderCreated(id, supplierId, now));
        return order;
    }

    public static SupplyOrder restore(long id, String supplierId, SupplyOrderStatus status,
                                      List<SupplyOrderLine> lines, Instant createdAt, LocalDate expectedDate,
                                      String rejectionReason, long version) {
        return new SupplyOrder(id, supplierId, status, lines, createdAt, expectedDate, rejectionReason, version);
    }

    public void addLine(SupplierProduct product, Quantity quantity) {
        requireDraft();
        require(product.supplierId().equals(supplierId), "Поставщик не поставляет «" + product.productName() + "»");
        require(quantity.isPositive(), "Количество в закупке должно быть больше нуля");
        for (int i = 0; i < lines.size(); i++) {
            SupplyOrderLine l = lines.get(i);
            if (l.productId().equals(product.productId())) {
                lines.set(i, new SupplyOrderLine(l.lineNo(), l.productId(), l.productName(), l.unit(),
                        l.quantity().plus(quantity)));
                return;
            }
        }
        int next = lines.stream().mapToInt(SupplyOrderLine::lineNo).max().orElse(0) + 1;
        lines.add(new SupplyOrderLine(next, product.productId(), product.productName(), product.unit(), quantity));
    }

    public void changeLine(int lineNo, Quantity quantity) {
        requireDraft();
        require(quantity.isPositive(), "Количество в закупке должно быть больше нуля");
        SupplyOrderLine l = line(lineNo);
        lines.set(lines.indexOf(l), new SupplyOrderLine(lineNo, l.productId(), l.productName(), l.unit(), quantity));
    }

    public void removeLine(int lineNo) {
        requireDraft();
        lines.remove(line(lineNo));
    }

    /**
     * Ключ идемпотентности отправки: при сбое SENT не фиксируется,
     * повторная отправка идёт с тем же ключом, и поставщик не создаёт второй заказ.
     */
    public String submissionKey() {
        return "supply-order-" + id;
    }

    /** SendSupplyOrder: вызывается после успешной передачи заказа в систему поставщика. */
    public void markSent(Instant now) {
        requireDraft();
        require(!lines.isEmpty(), "Отправить можно только непустой заказ");
        status = SupplyOrderStatus.SENT;
        raise(new SupplyOrderSent(id, supplierId, lines.stream()
                .map(l -> new SupplyLine(l.productId(), l.productName(), l.unit(), l.quantity().value()))
                .toList(), now));
    }

    public void ensureCanBeSent() {
        requireDraft();
        require(!lines.isEmpty(), "Отправить можно только непустой заказ");
    }

    /** RegisterSupplierResponse: подтверждение. */
    public void confirm(LocalDate expectedDate, Instant now) {
        requireSent();
        status = SupplyOrderStatus.CONFIRMED;
        this.expectedDate = expectedDate;
        raise(new SupplyOrderConfirmed(id, expectedDate, now));
    }

    /** RegisterSupplierResponse: отказ. Ожидание поставки отменяется политикой. */
    public void reject(String reason, Instant now) {
        requireSent();
        status = SupplyOrderStatus.REJECTED;
        this.rejectionReason = reason;
        raise(new SupplyOrderRejected(id, reason, now));
    }

    private void requireSent() {
        require(status == SupplyOrderStatus.SENT,
                "Ответ поставщика принимается только на отправленный заказ (сейчас: " + status.title() + ")");
    }

    private void requireDraft() {
        require(status == SupplyOrderStatus.DRAFT,
                "Заказ поставщику можно менять только в черновике (сейчас: " + status.title() + ")");
    }

    private SupplyOrderLine line(int lineNo) {
        return lines.stream().filter(l -> l.lineNo() == lineNo).findFirst()
                .orElseThrow(() -> new BusinessRuleViolation("В заказе нет строки №" + lineNo));
    }

    public long id() {
        return id;
    }

    public String supplierId() {
        return supplierId;
    }

    public SupplyOrderStatus status() {
        return status;
    }

    public List<SupplyOrderLine> lines() {
        return Collections.unmodifiableList(lines);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public LocalDate expectedDate() {
        return expectedDate;
    }

    public String rejectionReason() {
        return rejectionReason;
    }
}
