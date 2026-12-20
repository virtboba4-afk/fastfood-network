package ru.fastfood.purchasing.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.purchasing.domain.SupplierProduct;

/** Выходной порт: каталог поставщиков (внешние данные). */
public interface SupplierCatalog {

    record Supplier(String id, String name) {
    }

    List<Supplier> suppliers();

    Optional<Supplier> supplier(String supplierId);

    List<SupplierProduct> productsOf(String supplierId);

    Optional<SupplierProduct> product(String supplierId, String productId);
}
