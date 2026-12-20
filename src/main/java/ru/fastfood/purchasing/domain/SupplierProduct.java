package ru.fastfood.purchasing.domain;

/** Продукт из каталога поставщика глазами Purchasing. */
public record SupplierProduct(String supplierId, String productId, String productName, String unit) {
}
