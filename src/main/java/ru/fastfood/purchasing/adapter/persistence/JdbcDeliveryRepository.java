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

import ru.fastfood.purchasing.application.port.DeliveryRepository;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.DeliveryLine;
import ru.fastfood.purchasing.domain.DeliveryStatus;
import ru.fastfood.shared.application.ConcurrencyConflict;
import ru.fastfood.shared.domain.Quantity;

@Repository
class JdbcDeliveryRepository implements DeliveryRepository {

    private final JdbcClient jdbc;

    JdbcDeliveryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.sql("select nextval('delivery_seq')").query(Long.class).single();
    }

    @Override
    public Optional<Delivery> findById(long id) {
        return load("where id = :id", Map.of("id", id)).stream().findFirst();
    }

    @Override
    public Optional<Delivery> findBySupplyOrderId(long supplyOrderId) {
        return load("where supply_order_id = :id", Map.of("id", supplyOrderId)).stream().findFirst();
    }

    @Override
    public List<Delivery> findRecent(int limit) {
        return load("order by id desc limit :limit", Map.of("limit", limit));
    }

    @Override
    public void save(Delivery d) {
        long newVersion = d.version() + 1;
        if (d.version() == 0) {
            jdbc.sql("""
                    insert into delivery (id, supply_order_id, supplier_id, status, check_passed, note, created_at, version)
                    values (:id, :supplyOrderId, :supplier, :status, :passed, :note, :createdAt, :version)
                    """)
                    .param("id", d.id())
                    .param("supplyOrderId", d.supplyOrderId())
                    .param("supplier", d.supplierId())
                    .param("status", d.status().name())
                    .param("passed", d.checkPassed())
                    .param("note", d.note())
                    .param("createdAt", Timestamp.from(d.createdAt()))
                    .param("version", newVersion)
                    .update();
        } else {
            int updated = jdbc.sql("""
                    update delivery set status = :status, check_passed = :passed, note = :note, version = :newVersion
                    where id = :id and version = :version
                    """)
                    .param("status", d.status().name())
                    .param("passed", d.checkPassed())
                    .param("note", d.note())
                    .param("newVersion", newVersion)
                    .param("id", d.id())
                    .param("version", d.version())
                    .update();
            if (updated == 0) {
                throw new ConcurrencyConflict("Поставка №" + d.id() + " изменена параллельно");
            }
        }
        jdbc.sql("delete from delivery_line where delivery_id = :id").param("id", d.id()).update();
        for (DeliveryLine l : d.lines()) {
            jdbc.sql("""
                    insert into delivery_line (delivery_id, line_no, product_id, product_name, unit, quantity, expiry_date)
                    values (:id, :lineNo, :productId, :name, :unit, :qty, :expiry)
                    """)
                    .param("id", d.id())
                    .param("lineNo", l.lineNo())
                    .param("productId", l.productId())
                    .param("name", l.productName())
                    .param("unit", l.unit())
                    .param("qty", l.quantity().value())
                    .param("expiry", l.expiryDate() == null ? null : Date.valueOf(l.expiryDate()))
                    .update();
        }
        d.markSaved(newVersion);
    }

    private List<Delivery> load(String tail, Map<String, ?> params) {
        record Head(long id, long supplyOrderId, String supplierId, String status, Boolean checkPassed,
                    String note, Timestamp createdAt, long version) {
        }
        List<Head> heads = jdbc.sql("""
                select id, supply_order_id, supplier_id, status, check_passed, note, created_at, version
                from delivery
                """ + tail).params(params).query(Head.class).list();
        if (heads.isEmpty()) {
            return List.of();
        }
        Map<Long, List<DeliveryLine>> lines = new HashMap<>();
        jdbc.sql("""
                select delivery_id, line_no, product_id, product_name, unit, quantity, expiry_date
                from delivery_line where delivery_id in (:ids) order by line_no
                """)
                .param("ids", heads.stream().map(Head::id).toList())
                .query(rs -> {
                    Date expiry = rs.getDate("expiry_date");
                    lines.computeIfAbsent(rs.getLong("delivery_id"), k -> new ArrayList<>())
                            .add(new DeliveryLine(rs.getInt("line_no"), rs.getString("product_id"),
                                    rs.getString("product_name"), rs.getString("unit"),
                                    new Quantity(rs.getBigDecimal("quantity")),
                                    expiry == null ? null : expiry.toLocalDate()));
                });
        return heads.stream().map(h -> Delivery.restore(h.id(), h.supplyOrderId(), h.supplierId(),
                        DeliveryStatus.valueOf(h.status()), lines.getOrDefault(h.id(), List.of()), h.checkPassed(),
                        h.note(), h.createdAt().toInstant(), h.version()))
                .toList();
    }
}
