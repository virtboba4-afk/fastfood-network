package ru.fastfood.inventory.domain;

import java.time.Instant;

import ru.fastfood.shared.domain.Quantity;

/**
 * Результат подсчёта (TakeInventory), ещё не применённый к учёту. Подсчёт запас не меняет.
 *
 * @param countedQuantity      сколько насчитали физически
 * @param bookQuantityAtCount  сколько числилось по учёту в момент подсчёта
 * @param stockVersionAtCount  версия запаса в момент подсчёта: если после этого были движения,
 *                             корректировка (AdjustInventory) устарела и отклоняется
 */
public record InventoryCount(Quantity countedQuantity, Quantity bookQuantityAtCount, long stockVersionAtCount,
                             Instant countedAt) {
}
