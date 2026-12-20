package ru.fastfood.orders.adapter.persistence;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.CustomerOrderStatus;
import ru.fastfood.orders.domain.OrderLine;
import ru.fastfood.orders.domain.StatusChange;
import ru.fastfood.shared.application.ConcurrencyConflict;
import ru.fastfood.shared.domain.Money;

/** Адаптер хранения заказов в PostgreSQL. Агрегат сохраняется целиком, с проверкой версии. */
@Repository
class JdbcCustomerOrderRepository implements CustomerOrderRepository {

    private final JdbcClient jdbc;

    JdbcCustomerOrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.sql("select nextval('customer_order_seq')").query(Long.class).single();
    }

    @Override
    public Optional<CustomerOrder> findById(long id) {
        return load("where o.id = :id", Map.of("id", id)).stream().findFirst();
    }

    @Override
    public List<CustomerOrder> findByStatuses(List<CustomerOrderStatus> statuses) {
        return load("where o.status in (:statuses) order by o.id",
                Map.of("statuses", statuses.stream().map(Enum::name).toList()));
    }

    @Override
    public List<CustomerOrder> findRecent(int limit) {
        return load("where o.id in (select id from customer_order order by id desc limit :limit) order by o.id desc",
                Map.of("limit", limit));
    }

    @Override
    public void save(CustomerOrder order) {
        long newVersion = order.version() + 1;
        if (order.version() == 0) {
            jdbc.sql("insert into customer_order (id, status, created_at, version) values (:id, :status, :createdAt, :version)")
                    .param("id", order.id())
                    .param("status", order.status().name())
                    .param("createdAt", Timestamp.from(order.createdAt()))
                    .param("version", newVersion)
                    .update();
        } else {
            int updated = jdbc.sql("""
                    update customer_order set status = :status, version = :newVersion
                    where id = :id and version = :version
                    """)
                    .param("status", order.status().name())
                    .param("newVersion", newVersion)
                    .param("id", order.id())
                    .param("version", order.version())
                    .update();
            if (updated == 0) {
                throw new ConcurrencyConflict("Заказ №" + order.id() + " был изменён параллельно, обновите страницу");
            }
        }

        jdbc.sql("delete from customer_order_line where order_id = :id").param("id", order.id()).update();
        for (OrderLine line : order.lines()) {
            jdbc.sql("""
                    insert into customer_order_line (order_id, line_no, menu_item_id, name, unit_price, quantity, ready)
                    values (:orderId, :lineNo, :menuItemId, :name, :unitPrice, :quantity, :ready)
                    """)
                    .param("orderId", order.id())
                    .param("lineNo", line.lineNo())
                    .param("menuItemId", line.menuItemId())
                    .param("name", line.name())
                    .param("unitPrice", line.unitPrice().amount())
                    .param("quantity", line.quantity())
                    .param("ready", line.ready())
                    .update();
        }

        List<StatusChange> history = order.history();
        for (int seq = 0; seq < history.size(); seq++) {
            jdbc.sql("""
                    insert into customer_order_history (order_id, seq, status, at)
                    values (:orderId, :seq, :status, :at)
                    on conflict (order_id, seq) do nothing
                    """)
                    .param("orderId", order.id())
                    .param("seq", seq)
                    .param("status", history.get(seq).status().name())
                    .param("at", Timestamp.from(history.get(seq).at()))
                    .update();
        }
        order.markSaved(newVersion);
    }

    private List<CustomerOrder> load(String condition, Map<String, ?> params) {
        record Head(long id, String status, Timestamp createdAt, long version) {
        }
        List<Head> heads = jdbc.sql("select o.id, o.status, o.created_at, o.version from customer_order o " + condition)
                .params(params)
                .query(Head.class)
                .list();
        if (heads.isEmpty()) {
            return List.of();
        }
        List<Long> ids = heads.stream().map(Head::id).toList();

        Map<Long, List<OrderLine>> lines = new LinkedHashMap<>();
        jdbc.sql("""
                select order_id, line_no, menu_item_id, name, unit_price, quantity, ready
                from customer_order_line where order_id in (:ids) order by order_id, line_no
                """)
                .param("ids", ids)
                .query(rs -> {
                    lines.computeIfAbsent(rs.getLong("order_id"), k -> new ArrayList<>())
                            .add(OrderLine.restore(rs.getInt("line_no"), rs.getLong("menu_item_id"),
                                    rs.getString("name"), new Money(rs.getBigDecimal("unit_price")),
                                    rs.getInt("quantity"), rs.getBoolean("ready")));
                });

        Map<Long, List<StatusChange>> history = new LinkedHashMap<>();
        jdbc.sql("select order_id, status, at from customer_order_history where order_id in (:ids) order by order_id, seq")
                .param("ids", ids)
                .query(rs -> {
                    history.computeIfAbsent(rs.getLong("order_id"), k -> new ArrayList<>())
                            .add(new StatusChange(CustomerOrderStatus.valueOf(rs.getString("status")),
                                    rs.getTimestamp("at").toInstant()));
                });

        return heads.stream()
                .map(h -> CustomerOrder.restore(h.id(), CustomerOrderStatus.valueOf(h.status()),
                        lines.getOrDefault(h.id(), List.of()), history.getOrDefault(h.id(), List.of()),
                        h.createdAt().toInstant(), h.version()))
                .toList();
    }
}
