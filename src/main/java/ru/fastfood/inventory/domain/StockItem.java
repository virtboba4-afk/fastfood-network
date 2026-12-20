package ru.fastfood.inventory.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import ru.fastfood.inventory.api.CriticalStockLevelReached;
import ru.fastfood.inventory.api.ProductsWrittenOff;
import ru.fastfood.inventory.api.InventoryAdjusted;
import ru.fastfood.inventory.api.StockConsumed;
import ru.fastfood.inventory.api.InventoryTaken;
import ru.fastfood.inventory.api.StockReceived;
import ru.fastfood.shared.domain.AggregateRoot;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

/**
 * Корень агрегата «Складская позиция»: запас одного продукта на складе ресторана по партиям.
 *
 * <p>Инварианты:
 * <ul>
 *   <li>расход положителен и не превышает пригодный запас; при нарушении не меняется ничего;</li>
 *   <li>расход идёт по FEFO — сначала партии с ближайшим сроком годности; просроченные исключены;</li>
 *   <li>одно поступление (ключ поступления) оприходуется не более одного раза;</li>
 *   <li>подсчёт не меняет запас; корректировка применяется, только если версия запаса
 *       не изменилась после подсчёта (не было движений);</li>
 *   <li>при падении пригодного запаса ниже критического уровня возникает CriticalStockLevelReached.</li>
 * </ul>
 */
public class StockItem extends AggregateRoot {

    /** Порядок FEFO: ближайший срок годности первым, при равных — раньше поступившая партия. */
    static final Comparator<StockBatch> FEFO = Comparator.comparing(StockBatch::expiryDate)
            .thenComparing(StockBatch::receivedAt)
            .thenComparingLong(StockBatch::id);

    private final String productId;
    private final String productName;
    private final String unit;
    private final Quantity criticalLevel;
    private final List<StockBatch> batches;
    private InventoryCount pendingCount;
    /** Версия запаса: растёт при каждом движении (приход, расход, списание, корректировка). */
    private long stockVersion;

    private StockItem(String productId, String productName, String unit, Quantity criticalLevel,
                      List<StockBatch> batches, InventoryCount pendingCount, long stockVersion, long version) {
        super(version);
        this.productId = productId;
        this.productName = productName;
        this.unit = unit;
        this.criticalLevel = criticalLevel;
        this.batches = new ArrayList<>(batches);
        this.pendingCount = pendingCount;
        this.stockVersion = stockVersion;
    }

    public static StockItem register(String productId, String productName, String unit, Quantity criticalLevel) {
        return new StockItem(productId, productName, unit, criticalLevel, List.of(), null, 0, 0);
    }

    public static StockItem restore(String productId, String productName, String unit, Quantity criticalLevel,
                                    List<StockBatch> batches, InventoryCount pendingCount, long stockVersion,
                                    long version) {
        return new StockItem(productId, productName, unit, criticalLevel, batches, pendingCount, stockVersion,
                version);
    }

    /**
     * Оприходовать продукцию новой партией.
     *
     * @return false, если это поступление уже было оприходовано (повторная обработка ничего не меняет)
     */
    public boolean receive(String receiptKey, Quantity quantity, LocalDate expiryDate,
                           LocalDate today, Instant now) {
        if (hasReceipt(receiptKey)) {
            return false;
        }
        require(quantity.isPositive(), "Оприходовать можно только положительное количество");
        require(!today.isAfter(expiryDate),
                "Нельзя оприходовать просроченную продукцию: срок годности " + expiryDate);
        batches.add(new StockBatch(0, receiptKey, quantity, expiryDate, now));
        stockVersion++;
        raise(new StockReceived(productId, receiptKey, quantity.value(), expiryDate, now));
        return true;
    }

    public boolean hasReceipt(String receiptKey) {
        return batches.stream().anyMatch(b -> b.receiptKey().equals(receiptKey));
    }

    public void consume(Quantity quantity, LocalDate today, Instant now) {
        require(quantity.isPositive(), "Расход должен быть больше нуля");
        Quantity usable = usableQuantity(today);
        if (usable.isLessThan(quantity)) {
            throw new BusinessRuleViolation("Недостаточно пригодного запаса «" + productName + "»: есть "
                    + usable + " " + unit + ", требуется " + quantity + " " + unit);
        }
        Quantity before = usable;
        Quantity remaining = quantity;
        for (StockBatch batch : batches.stream().filter(b -> b.isUsableOn(today)).sorted(FEFO).toList()) {
            if (remaining.isZero()) {
                break;
            }
            Quantity taken = batch.quantity().min(remaining);
            replace(batch, batch.withQuantity(batch.quantity().minus(taken)));
            remaining = remaining.minus(taken);
        }
        stockVersion++;
        raise(new StockConsumed(productId, quantity.value(), now));
        checkCriticalLevel(before, today, now);
    }

    /** @return списанное количество (ноль, если списывать нечего) */
    public Quantity writeOffExpiredProducts(LocalDate today, Instant now) {
        Quantity before = usableQuantity(today);
        List<StockBatch> expired = batches.stream()
                .filter(b -> b.quantity().isPositive() && b.isExpiredOn(today))
                .toList();
        Quantity total = Quantity.ZERO;
        for (StockBatch batch : expired) {
            total = total.plus(batch.quantity());
            replace(batch, batch.withQuantity(Quantity.ZERO));
        }
        if (!expired.isEmpty()) {
            stockVersion++;
            raise(new ProductsWrittenOff(productId, total.value(), expired.size(), now));
            checkCriticalLevel(before, today, now);
        }
        return total;
    }

    /** Зафиксировать физический подсчёт. Учётный остаток в этот момент запоминается. */
    public void takeInventory(Quantity counted, Instant now) {
        pendingCount = new InventoryCount(counted, bookQuantity(), stockVersion, now);
        raise(new InventoryTaken(productId, counted.value(), pendingCount.bookQuantityAtCount().value(), now));
    }

    /**
     * Применить корректировку по последнему подсчёту.
     * Недостача списывается по FEFO, излишек оприходуется отдельной партией с указанным сроком.
     */
    public void adjustInventory(LocalDate surplusExpiryDate, LocalDate today, Instant now) {
        require(pendingCount != null, "Нет подсчёта, ожидающего корректировки");
        Quantity book = bookQuantity();
        if (stockVersion != pendingCount.stockVersionAtCount()) {
            throw new BusinessRuleViolation("После подсчёта были движения запаса (версия при подсчёте "
                    + pendingCount.stockVersionAtCount() + ", сейчас " + stockVersion + "; по учёту было "
                    + pendingCount.bookQuantityAtCount() + " " + unit + ", сейчас " + book + " " + unit
                    + "). Корректировка устарела — выполните подсчёт заново");
        }
        Quantity usableBefore = usableQuantity(today);
        Quantity counted = pendingCount.countedQuantity();
        if (counted.isLessThan(book)) {
            Quantity shortage = book.minus(counted);
            for (StockBatch batch : batches.stream().filter(b -> b.quantity().isPositive()).sorted(FEFO).toList()) {
                if (shortage.isZero()) {
                    break;
                }
                Quantity taken = batch.quantity().min(shortage);
                replace(batch, batch.withQuantity(batch.quantity().minus(taken)));
                shortage = shortage.minus(taken);
            }
        } else if (book.isLessThan(counted)) {
            require(surplusExpiryDate != null, "Для излишка нужно указать срок годности");
            require(!today.isAfter(surplusExpiryDate), "Срок годности излишка уже истёк");
            batches.add(new StockBatch(0, "count:" + productId + ":" + now.toEpochMilli(),
                    counted.minus(book), surplusExpiryDate, now));
        }
        stockVersion++;
        raise(new InventoryAdjusted(productId, counted.value().subtract(book.value()), now));
        pendingCount = null;
        checkCriticalLevel(usableBefore, today, now);
    }

    /** Событие возникает при пересечении порога вниз, а не при каждом расходе ниже порога. */
    private void checkCriticalLevel(Quantity usableBefore, LocalDate today, Instant now) {
        Quantity usableAfter = usableQuantity(today);
        if (!usableBefore.isLessThan(criticalLevel) && usableAfter.isLessThan(criticalLevel)) {
            raise(new CriticalStockLevelReached(productId, productName, usableAfter.value(),
                    criticalLevel.value(), unit, now));
        }
    }

    public boolean isBelowCriticalLevel(LocalDate today) {
        return usableQuantity(today).isLessThan(criticalLevel);
    }

    /** Пригодный запас: непросроченные партии. */
    public Quantity usableQuantity(LocalDate today) {
        return batches.stream()
                .filter(b -> b.isUsableOn(today))
                .map(StockBatch::quantity)
                .reduce(Quantity.ZERO, Quantity::plus);
    }

    /** Учётный остаток: всё, что числится на складе, включая ещё не списанную просрочку. */
    public Quantity bookQuantity() {
        return batches.stream().map(StockBatch::quantity).reduce(Quantity.ZERO, Quantity::plus);
    }

    /** Партии с ненулевым остатком в порядке FEFO. */
    public List<StockBatch> activeBatches() {
        return batches.stream().filter(b -> b.quantity().isPositive()).sorted(FEFO).toList();
    }

    public List<StockBatch> batches() {
        return Collections.unmodifiableList(batches);
    }

    public long stockVersion() {
        return stockVersion;
    }

    public Optional<InventoryCount> pendingCount() {
        return Optional.ofNullable(pendingCount);
    }

    public String productId() {
        return productId;
    }

    public String productName() {
        return productName;
    }

    public String unit() {
        return unit;
    }

    public Quantity criticalLevel() {
        return criticalLevel;
    }

    private void replace(StockBatch oldBatch, StockBatch newBatch) {
        batches.set(batches.indexOf(oldBatch), newBatch);
    }
}
