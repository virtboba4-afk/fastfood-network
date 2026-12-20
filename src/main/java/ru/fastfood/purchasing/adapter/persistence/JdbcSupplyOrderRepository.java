package ru.fastfood.purchasing.adapter.persistence;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ru.fastfood.purchasing.application.port.SupplyOrderRepository;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.purchasing.domain.SupplyOrderLine;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.application.ConcurrencyConflict;
import ru.fastfood.shared.domain.Quantity;

@Repository
class JdbcSupplyOrderRepository implements SupplyOrderRepository {

    private final JdbcClient jdbc;

    JdbcSupplyOrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.sql("select nextval('supply_order_seq')").query(Long.class).single();
    }

    @Override
    public Optional<SupplyOrder> findById(long id) {
        return load("where id = :id", Map.of("id", id)).stream().findFirst();
    }

    @Override
    public List<SupplyOrder> findRecent(int limit) {
        return load("order by id desc limit :limit", Map.of("limit", limit));
    }

    @Override
    public void save(SupplyOrder order) {
        long newVersion = order.version() + 1;
        if (order.version() == 0) {
            jdbc.sql("""
                    insert into supply_order (id, supplier_id, status, created_at, expected_date, rejection_reason, version)
                    values (:id, :supplier, :status, :createdAt, :expected, :reason, :version)
                    """)
                    .param("id", order.id())
                    .param("supplier", order.supplierId())
                    .param("status", order.status().name())
                    .param("createdAt", Timestamp.from(order.createdAt()))
                    .param("expected", order.expectedDate() == null ? null : Date.valueOf(order.expectedDate()))
                    .param("reason", order.rejectionReason())
                    .param("version", newVersion)
                    .update();
        } else {
            int updated = jdbc.sql("""
                    update supply_order set status = :status, expected_date = :expected,
                           rejection_reason = :reason, version = :newVersion
                    where id = :id and version = :version
                    """)
                    .param("status", order.status().name())
                    .param("expected", order.expectedDate() == null ? null : Date.valueOf(order.expectedDate()))
                    .param("reason", order.rejectionReason())
                    .param("newVersion", newVersion)
                    .param("id", order.id())
                    .param("version", order.version())
                    .update();
            if (updated == 0) {
                throw new ConcurrencyConflict("Заказ поставщику №" + order.id() + " изменён параллельно");
            }
        }
        jdbc.sql("delete from supply_order_line where supply_order_id = :id").param("id", order.id()).update();
        for (SupplyOrderLine l : order.lines()) {
            jdbc.sql("""
                    insert into supply_order_line (supply_order_id, line_no, product_id, product_name, unit, quantity)
                    values (:id, :lineNo, :productId, :name, :unit, :qty)
                    """)
                    .param("id", order.id())
                    .param("lineNo", l.lineNo())
                    .param("productId", l.productId())
                    .param("name", l.productName())
                    .param("unit", l.unit())
                    .param("qty", l.quantity().value())
                    .update();
        }
        order.markSaved(newVersion);
    }

    private List<SupplyOrder> load(String tail, Map<String, ?> params) {
        record Head(long id, String supplierId, String status, Timestamp createdAt, Date expectedDate,
                    String rejectionReason, long version) {
        }
        List<Head> heads = jdbc.sql("""
                select id, supplier_id, status, created_at, expected_date, rejection_reason, version
                from supply_order
                """ + tail).params(params).query(Head.class).list();
        if (heads.isEmpty()) {
            return List.of();
        }
        Map<Long, List<SupplyOrderLine>> lines = new HashMap<>();
        jdbc.sql("""
                select supply_order_id, line_no, product_id, product_name, unit, quantity
                from supply_order_line where supply_order_id in (:ids) order by line_no
                """)
                .param("ids", heads.stream().map(Head::id).toList())
                .query(rs -> {
                    lines.computeIfAbsent(rs.getLong("supply_order_id"), k -> new ArrayList<>())
                            .add(new SupplyOrderLine(rs.getInt("line_no"), rs.getString("product_id"),
                                    rs.getString("product_name"), rs.getString("unit"),
                                    new Quantity(rs.getBigDecimal("quantity"))));
                });
        return heads.stream().map(h -> SupplyOrder.restore(h.id(), h.supplierId(),
                        SupplyOrderStatus.valueOf(h.status()), lines.getOrDefault(h.id(), List.of()),
                        h.createdAt().toInstant(), h.expectedDate() == null ? null : h.expectedDate().toLocalDate(),
                        h.rejectionReason(), h.version()))
                .toList();
    }
}
