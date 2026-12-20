package ru.fastfood.inventory.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.inventory.domain.StockItem;

/** Выходной порт: хранилище складских позиций. */
public interface StockItemRepository {

    Optional<StockItem> findById(String productId);

    List<StockItem> findAll();

    /** @throws ru.fastfood.shared.application.ConcurrencyConflict при параллельном изменении */
    void save(StockItem item);
}
