package ru.fastfood.analytics.adapter.clickhouse;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ru.fastfood.analytics.application.CompletedOrderFact;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;

/**
 * Модель чтения CompletedOrdersStats в ClickHouse.
 *
 * <p>Идемпотентность: таблица ReplacingMergeTree с ключом order_id. Повторная вставка
 * того же заказа даёт строку-дубликат, которую ClickHouse схлопывает при слиянии частей,
 * а запросы с FINAL видят ровно одну строку на заказ уже сейчас.
 */
@Component
public class ClickHouseCompletedOrdersStore implements CompletedOrdersReadModel {

    private static final Logger log = LoggerFactory.getLogger(ClickHouseCompletedOrdersStore.class);

    static final String DDL = """
            CREATE TABLE IF NOT EXISTS completed_orders
            (
                order_id     UInt64,
                completed_at DateTime64(3, 'UTC'),
                total_amount Decimal(14, 2),
                items_count  UInt32,
                loaded_at    DateTime64(3, 'UTC') DEFAULT now64(3)
            )
            ENGINE = ReplacingMergeTree(loaded_at)
            ORDER BY order_id
            """;

    private final ClickHouseProperties properties;
    private final ClickHouseOutageSwitch outage;
    private volatile boolean schemaReady;

    ClickHouseCompletedOrdersStore(ClickHouseProperties properties, ClickHouseOutageSwitch outage) {
        this.properties = properties;
        this.outage = outage;
        try {
            ensureSchema();
        } catch (SQLException e) {
            // Приложение стартует и без ClickHouse: операционные функции от него не зависят.
            log.warn("ClickHouse недоступен при старте, таблица будет создана при первом обращении: {}", e.getMessage());
        }
    }

    @Override
    public void upsert(List<CompletedOrderFact> facts) {
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO completed_orders (order_id, completed_at, total_amount, items_count)
                     SELECT ?, fromUnixTimestamp64Milli(toInt64(?), 'UTC'), toDecimal128(?, 2), ?
                     """)) {
            for (CompletedOrderFact f : facts) {
                ps.setLong(1, f.orderId());
                ps.setLong(2, f.completedAt().toEpochMilli());
                ps.setString(3, f.totalAmount().toPlainString());
                ps.setInt(4, f.itemsCount());
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось записать в ClickHouse: " + e.getMessage(), e);
        }
    }

    @Override
    public CompletedOrdersStats.Totals totals(Instant from, Instant to, ZoneId zone) {
        String sql = """
                SELECT toDate(completed_at, ?) AS day, count() AS orders, sum(total_amount) AS total
                FROM completed_orders FINAL
                WHERE completed_at >= fromUnixTimestamp64Milli(toInt64(?), 'UTC')
                  AND completed_at <  fromUnixTimestamp64Milli(toInt64(?), 'UTC')
                GROUP BY day
                ORDER BY day
                """;
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, zone.getId());
            ps.setLong(2, from.toEpochMilli());
            ps.setLong(3, to.toEpochMilli());
            List<CompletedOrdersStats.Daily> days = new ArrayList<>();
            long count = 0;
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate day = LocalDate.parse(rs.getString("day"));
                    long orders = rs.getLong("orders");
                    BigDecimal sum = rs.getBigDecimal("total").setScale(2);
                    days.add(new CompletedOrdersStats.Daily(day, orders, sum));
                    count += orders;
                    total = total.add(sum);
                }
            }
            return new CompletedOrdersStats.Totals(count, total, days);
        } catch (SQLException e) {
            throw new IllegalStateException("ClickHouse недоступен: " + e.getMessage(), e);
        }
    }

    /** Полная очистка модели чтения (используется при перестроении). */
    public void truncate() throws SQLException {
        try (Connection c = connect(); Statement st = c.createStatement()) {
            st.execute("TRUNCATE TABLE IF EXISTS completed_orders");
        }
    }

    private Connection connect() throws SQLException {
        if (outage.isDown()) {
            throw new SQLException("ClickHouse недоступен (имитация сбоя включена)");
        }
        if (!schemaReady) {
            ensureSchema();
        }
        return open();
    }

    private void ensureSchema() throws SQLException {
        try (Connection c = open(); Statement st = c.createStatement()) {
            st.execute(DDL);
            schemaReady = true;
        }
    }

    private Connection open() throws SQLException {
        Properties p = new Properties();
        p.setProperty("user", properties.username());
        p.setProperty("password", properties.password());
        return DriverManager.getConnection(properties.url(), p);
    }
}
