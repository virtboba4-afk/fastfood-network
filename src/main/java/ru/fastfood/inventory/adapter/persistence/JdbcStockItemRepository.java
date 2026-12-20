package ru.fastfood.inventory.adapter.persistence;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ru.fastfood.inventory.application.port.StockItemRepository;
import ru.fastfood.inventory.domain.StockBatch;
import ru.fastfood.inventory.domain.InventoryCount;
import ru.fastfood.inventory.domain.StockItem;
import ru.fastfood.shared.application.ConcurrencyConflict;
import ru.fastfood.shared.domain.Quantity;

/** Адаптер хранения складских позиций в PostgreSQL. */
@Repository
class JdbcStockItemRepository implements StockItemRepository {

    private final JdbcClient jdbc;

    JdbcStockItemRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<StockItem> findById(String productId) {
        return load("where s.product_id = :id", Map.of("id", productId)).stream().findFirst();
    }

    @Override
    public List<StockItem> findAll() {
        return load("order by s.product_name", Map.of());
    }

    @Override
    public void save(StockItem item) {
        long newVersion = item.version() + 1;
        InventoryCount count = item.pendingCount().orElse(null);
        if (item.version() == 0) {
            jdbc.sql("""
                    insert into stock_item (product_id, product_name, unit, critical_level, stock_version,
                                            pending_counted, pending_book, pending_counted_at,
                                            pending_stock_version, version)
                    values (:id, :name, :unit, :critical, :stockVersion, :counted, :book, :countedAt,
                            :countStockVersion, :version)
                    """)
                    .param("id", item.productId())
                    .param("name", item.productName())
                    .param("unit", item.unit())
                    .param("critical", item.criticalLevel().value())
                    .param("stockVersion", item.stockVersion())
                    .param("countStockVersion", count == null ? null : count.stockVersionAtCount())
                    .param("counted", count == null ? null : count.countedQuantity().value())
                    .param("book", count == null ? null : count.bookQuantityAtCount().value())
                    .param("countedAt", count == null ? null : Timestamp.from(count.countedAt()))
                    .param("version", newVersion)
                    .update();
        } else {
            int updated = jdbc.sql("""
                    update stock_item
                    set stock_version = :stockVersion,
                        pending_counted = :counted, pending_book = :book, pending_counted_at = :countedAt,
                        pending_stock_version = :countStockVersion,
                        version = :newVersion
                    where product_id = :id and version = :version
                    """)
                    .param("counted", count == null ? null : count.countedQuantity().value())
                    .param("book", count == null ? null : count.bookQuantityAtCount().value())
                    .param("countedAt", count == null ? null : Timestamp.from(count.countedAt()))
                    .param("stockVersion", item.stockVersion())
                    .param("countStockVersion", count == null ? null : count.stockVersionAtCount())
                    .param("newVersion", newVersion)
                    .param("id", item.productId())
                    .param("version", item.version())
                    .update();
            if (updated == 0) {
                throw new ConcurrencyConflict("Запас «" + item.productName()
                        + "» изменён параллельной операцией, повторите действие");
            }
        }

        for (StockBatch batch : item.batches()) {
            if (batch.id() == 0) {
                jdbc.sql("""
                        insert into stock_batch (product_id, receipt_key, quantity, expiry_date, received_at)
                        values (:productId, :receiptKey, :quantity, :expiry, :receivedAt)
                        """)
                        .param("productId", item.productId())
                        .param("receiptKey", batch.receiptKey())
                        .param("quantity", batch.quantity().value())
                        .param("expiry", batch.expiryDate())
                        .param("receivedAt", Timestamp.from(batch.receivedAt()))
                        .update();
            } else {
                jdbc.sql("update stock_batch set quantity = :quantity where id = :id")
                        .param("quantity", batch.quantity().value())
                        .param("id", batch.id())
                        .update();
            }
        }
        item.markSaved(newVersion);
    }

    private List<StockItem> load(String tail, Map<String, ?> params) {
        record Head(String productId, String productName, String unit, BigDecimal criticalLevel,
                    long stockVersion, BigDecimal pendingCounted, BigDecimal pendingBook,
                    Timestamp pendingCountedAt, Long pendingStockVersion, long version) {
        }
        List<Head> heads = jdbc.sql("""
                select s.product_id, s.product_name, s.unit, s.critical_level, s.stock_version,
                       s.pending_counted, s.pending_book, s.pending_counted_at, s.pending_stock_version,
                       s.version
                from stock_item s
                """ + tail)
                .params(params)
                .query(Head.class)
                .list();
        if (heads.isEmpty()) {
            return List.of();
        }
        Map<String, List<StockBatch>> batches = new HashMap<>();
        jdbc.sql("""
                select id, product_id, receipt_key, quantity, expiry_date, received_at
                from stock_batch where product_id in (:ids) order by id
                """)
                .param("ids", heads.stream().map(Head::productId).toList())
                .query(rs -> {
                    batches.computeIfAbsent(rs.getString("product_id"), k -> new ArrayList<>())
                            .add(new StockBatch(rs.getLong("id"), rs.getString("receipt_key"),
                                    new Quantity(rs.getBigDecimal("quantity")),
                                    rs.getDate("expiry_date").toLocalDate(),
                                    rs.getTimestamp("received_at").toInstant()));
                });
        return heads.stream()
                .map(h -> StockItem.restore(h.productId(), h.productName(), h.unit(),
                        new Quantity(h.criticalLevel()),
                        batches.getOrDefault(h.productId(), List.of()),
                        h.pendingCounted() == null ? null : new InventoryCount(new Quantity(h.pendingCounted()),
                                new Quantity(h.pendingBook()), h.pendingStockVersion(),
                                h.pendingCountedAt().toInstant()),
                        h.stockVersion(), h.version()))
                .toList();
    }
}
