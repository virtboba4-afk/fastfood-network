package ru.fastfood.inventory.domain;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.fastfood.inventory.api.CriticalStockLevelReached;
import ru.fastfood.inventory.api.ProductsWrittenOff;
import ru.fastfood.shared.domain.BusinessRuleViolation;
import ru.fastfood.shared.domain.Quantity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Бизнес-правила склада: FEFO, просрочка, идемпотентность, инвентаризация, критический запас. */
class StockItemTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    static final Instant NOW = Instant.parse("2026-12-16T09:00:00Z");

    StockItem beef;

    @BeforeEach
    void setUp() {
        beef = StockItem.register("BEEF", "Говядина", "кг", Quantity.of(1));
    }

    @Test
    void fefoConsumesNearestExpiryFirst() {
        // партии 3 кг и 4 кг с разными сроками, расход 5 кг оставляет 2 кг во второй партии
        beef.receive("r-late", Quantity.of(4), TODAY.plusDays(10), TODAY, NOW);
        beef.receive("r-early", Quantity.of(3), TODAY.plusDays(2), TODAY, NOW);

        beef.consume(Quantity.of(5), TODAY, NOW);

        assertThat(beef.activeBatches()).singleElement().satisfies(b -> {
            assertThat(b.receiptKey()).isEqualTo("r-late");
            assertThat(b.quantity()).isEqualTo(Quantity.of(2));
        });
    }

    @Test
    void consumptionAboveUsableStockIsRejectedWithoutPartialChange() {
        beef.receive("r1", Quantity.of(3), TODAY.plusDays(2), TODAY, NOW);
        beef.receive("r2", Quantity.of(4), TODAY.plusDays(5), TODAY, NOW);
        beef.pullEvents();

        assertThatThrownBy(() -> beef.consume(Quantity.of(8), TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class)
                .hasMessageContaining("Недостаточно");

        assertThat(beef.usableQuantity(TODAY)).isEqualTo(Quantity.of(7));
        assertThat(beef.pullEvents()).isEmpty();
    }

    @Test
    void consumptionMustBePositive() {
        beef.receive("r1", Quantity.of(3), TODAY.plusDays(2), TODAY, NOW);
        assertThatThrownBy(() -> beef.consume(Quantity.ZERO, TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void expiredBatchesAreExcludedFromConsumption() {
        beef.receive("old", Quantity.of(5), TODAY.plusDays(1), TODAY, NOW);
        beef.receive("fresh", Quantity.of(2), TODAY.plusDays(7), TODAY, NOW);
        LocalDate later = TODAY.plusDays(2); // партия «old» просрочена

        assertThat(beef.usableQuantity(later)).isEqualTo(Quantity.of(2));
        assertThatThrownBy(() -> beef.consume(Quantity.of(3), later, NOW))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void expiryDateIsInclusive() {
        beef.receive("r1", Quantity.of(2), TODAY, TODAY, NOW);
        assertThat(beef.usableQuantity(TODAY)).isEqualTo(Quantity.of(2));
        assertThat(beef.usableQuantity(TODAY.plusDays(1))).isEqualTo(Quantity.ZERO);
    }

    @Test
    void writeOffRemovesOnlyExpiredBatches() {
        beef.receive("old", Quantity.of(5), TODAY.plusDays(1), TODAY, NOW);
        beef.receive("fresh", Quantity.of(2), TODAY.plusDays(7), TODAY, NOW);
        beef.pullEvents();

        Quantity written = beef.writeOffExpiredProducts(TODAY.plusDays(2), NOW);

        assertThat(written).isEqualTo(Quantity.of(5));
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(2));
        assertThat(beef.pullEvents()).hasAtLeastOneElementOfType(ProductsWrittenOff.class);
    }

    @Test
    void repeatedReceiptDoesNotDoubleStock() {
        assertThat(beef.receive("delivery-7/line-1", Quantity.of(4), TODAY.plusDays(5), TODAY, NOW)).isTrue();
        assertThat(beef.receive("delivery-7/line-1", Quantity.of(4), TODAY.plusDays(5), TODAY, NOW)).isFalse();
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(4));
    }

    @Test
    void expiredProductCannotBeReceived() {
        assertThatThrownBy(() -> beef.receive("r1", Quantity.of(1), TODAY.minusDays(1), TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void staleCountAdjustmentIsRejected() {
        // изменение остатка после подсчёта не позволяет применить устаревшую корректировку
        beef.receive("r1", Quantity.of(10), TODAY.plusDays(5), TODAY, NOW);
        beef.takeInventory(Quantity.of(9), NOW);
        beef.consume(Quantity.of(2), TODAY, NOW); // остаток изменился после подсчёта

        assertThatThrownBy(() -> beef.adjustInventory(null, TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class)
                .hasMessageContaining("После подсчёта были движения");
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(8));
    }

    @Test
    void movementsAfterCountAreDetectedEvenIfQuantityIsTheSame() {
        // приход и расход на одинаковое количество: остаток тот же, но подсчёт уже не актуален
        beef.receive("r1", Quantity.of(10), TODAY.plusDays(5), TODAY, NOW);
        beef.takeInventory(Quantity.of(9), NOW);
        beef.receive("r2", Quantity.of(2), TODAY.plusDays(8), TODAY, NOW);
        beef.consume(Quantity.of(2), TODAY, NOW);
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(10));

        assertThatThrownBy(() -> beef.adjustInventory(null, TODAY, NOW))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void countItselfDoesNotChangeStock() {
        beef.receive("r1", Quantity.of(10), TODAY.plusDays(5), TODAY, NOW);
        long version = beef.stockVersion();
        beef.takeInventory(Quantity.of(7), NOW);
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(10));
        assertThat(beef.stockVersion()).isEqualTo(version);
    }

    @Test
    void countAdjustmentWritesOffShortageByFefo() {
        beef.receive("early", Quantity.of(3), TODAY.plusDays(2), TODAY, NOW);
        beef.receive("late", Quantity.of(4), TODAY.plusDays(9), TODAY, NOW);
        beef.takeInventory(Quantity.of(6), NOW);

        beef.adjustInventory(null, TODAY, NOW);

        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(6));
        assertThat(beef.activeBatches().getFirst().quantity()).isEqualTo(Quantity.of(2));
        assertThat(beef.pendingCount()).isEmpty();
    }

    @Test
    void countAdjustmentAddsSurplusAsBatch() {
        beef.receive("r1", Quantity.of(3), TODAY.plusDays(2), TODAY, NOW);
        beef.takeInventory(Quantity.of(5), NOW);
        beef.adjustInventory(TODAY.plusDays(4), TODAY, NOW);
        assertThat(beef.bookQuantity()).isEqualTo(Quantity.of(5));
    }

    @Test
    void criticalLevelEventIsRaisedWhenThresholdIsCrossed() {
        beef.receive("r1", Quantity.of(3), TODAY.plusDays(5), TODAY, NOW);
        beef.pullEvents();

        beef.consume(Quantity.of(1), TODAY, NOW); // 2 кг — выше порога 1 кг
        assertThat(beef.pullEvents()).noneMatch(e -> e instanceof CriticalStockLevelReached);

        beef.consume(Quantity.of("1.5"), TODAY, NOW); // 0,5 кг — ниже порога
        assertThat(beef.pullEvents()).anyMatch(e -> e instanceof CriticalStockLevelReached);

        beef.consume(Quantity.of("0.2"), TODAY, NOW); // уже ниже порога — повторно не сообщаем
        assertThat(beef.pullEvents()).noneMatch(e -> e instanceof CriticalStockLevelReached);
    }
}
