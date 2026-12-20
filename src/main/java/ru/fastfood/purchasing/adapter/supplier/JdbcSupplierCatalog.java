package ru.fastfood.purchasing.adapter.supplier;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import ru.fastfood.purchasing.application.port.SupplierCatalog;
import ru.fastfood.purchasing.domain.SupplierProduct;

/** Каталог поставщиков из демонстрационных данных. */
@Component
class JdbcSupplierCatalog implements SupplierCatalog {

    private final JdbcClient jdbc;

    JdbcSupplierCatalog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Supplier> suppliers() {
        return jdbc.sql("select id, name from supplier order by name").query(Supplier.class).list();
    }

    @Override
    public Optional<Supplier> supplier(String supplierId) {
        return jdbc.sql("select id, name from supplier where id = :id").param("id", supplierId)
                .query(Supplier.class).optional();
    }

    @Override
    public List<SupplierProduct> productsOf(String supplierId) {
        return jdbc.sql("""
                select supplier_id, product_id, product_name, unit from supplier_product
                where supplier_id = :id order by product_name
                """).param("id", supplierId).query(SupplierProduct.class).list();
    }

    @Override
    public Optional<SupplierProduct> product(String supplierId, String productId) {
        return jdbc.sql("""
                select supplier_id, product_id, product_name, unit from supplier_product
                where supplier_id = :s and product_id = :p
                """).param("s", supplierId).param("p", productId).query(SupplierProduct.class).optional();
    }
}
