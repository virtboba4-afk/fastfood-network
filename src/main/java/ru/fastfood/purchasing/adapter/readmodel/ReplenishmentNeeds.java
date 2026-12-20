package ru.fastfood.purchasing.adapter.readmodel;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import ru.fastfood.inventory.api.CriticalStockLevelReached;
import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.purchasing.api.SupplyOrderSent;

/**
 * Модель чтения «Поставщики и потребность»: информация менеджеру для решения о закупке.
 * Открывается событием CriticalStockLevelReached, закрывается отправкой закупки с этим продуктом.
 * Закупка не создаётся автоматически — решение за менеджером.
 */
@Component
public class ReplenishmentNeeds {

    public record Need(String productId, String productName, String unit, BigDecimal usableQuantity,
                       BigDecimal criticalLevel, Instant raisedAt, List<String> supplierIds) {
    }

    private final JdbcClient jdbc;

    ReplenishmentNeeds(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    void on(CriticalStockLevelReached event) {
        jdbc.sql("""
                insert into replenishment_need (product_id, product_name, unit, usable_quantity, critical_level, raised_at)
                values (:id, :name, :unit, :usable, :critical, :at)
                on conflict (product_id) do update set
                    usable_quantity = excluded.usable_quantity, critical_level = excluded.critical_level,
                    raised_at = excluded.raised_at, resolved_at = null, resolution = null
                """)
                .param("id", event.productId())
                .param("name", event.productName())
                .param("unit", event.unit())
                .param("usable", event.usableQuantity())
                .param("critical", event.criticalLevel())
                .param("at", Timestamp.from(event.occurredAt()))
                .update();
    }

    @EventListener
    void on(SupplyOrderSent event) {
        for (SupplyLine line : event.lines()) {
            jdbc.sql("""
                    update replenishment_need set resolved_at = :at, resolution = :resolution
                    where product_id = :id and resolved_at is null
                    """)
                    .param("at", Timestamp.from(event.occurredAt()))
                    .param("resolution", "Заказ поставщику №" + event.supplyOrderId())
                    .param("id", line.productId())
                    .update();
        }
    }

    public void dismiss(String productId) {
        jdbc.sql("""
                update replenishment_need set resolved_at = now(), resolution = 'Отложено менеджером'
                where product_id = :id and resolved_at is null
                """).param("id", productId).update();
    }

    public List<Need> open() {
        return jdbc.sql("""
                select n.product_id, n.product_name, n.unit, n.usable_quantity, n.critical_level, n.raised_at,
                       coalesce(array_agg(sp.supplier_id order by sp.supplier_id)
                                filter (where sp.supplier_id is not null), '{}') as suppliers
                from replenishment_need n
                left join supplier_product sp on sp.product_id = n.product_id
                where n.resolved_at is null
                group by n.product_id
                order by n.raised_at
                """)
                .query((rs, i) -> new Need(rs.getString("product_id"), rs.getString("product_name"),
                        rs.getString("unit"), rs.getBigDecimal("usable_quantity"), rs.getBigDecimal("critical_level"),
                        rs.getTimestamp("raised_at").toInstant(),
                        List.of((String[]) rs.getArray("suppliers").getArray())))
                .list();
    }
}
