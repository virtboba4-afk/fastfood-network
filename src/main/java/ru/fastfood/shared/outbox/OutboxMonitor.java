package ru.fastfood.shared.outbox;

import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Состояние очереди outbox для страницы «Система». */
@Component
public class OutboxMonitor {

    public record Status(long pending, long failing, Instant oldestPendingAt, String lastError,
                         long processedTotal) {
    }

    private final JdbcClient jdbc;

    public OutboxMonitor(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Status status() {
        return jdbc.sql("""
                select
                    count(*) filter (where processed_at is null)                  as pending,
                    count(*) filter (where processed_at is null and attempts > 0) as failing,
                    min(occurred_at) filter (where processed_at is null)          as oldest,
                    count(*) filter (where processed_at is not null)              as processed,
                    (select last_error from outbox_message
                      where processed_at is null and last_error is not null
                      order by id limit 1)                                        as last_error
                from outbox_message
                """)
                .query((rs, n) -> new Status(
                        rs.getLong("pending"),
                        rs.getLong("failing"),
                        rs.getTimestamp("oldest") == null ? null : rs.getTimestamp("oldest").toInstant(),
                        rs.getString("last_error"),
                        rs.getLong("processed")))
                .single();
    }

    /**
     * Повторная обработка: последние N доставленных сообщений
     * снова помечаются необработанными. Идемпотентный получатель не должен
     * учесть их второй раз.
     */
    @Transactional
    public int requeueLastProcessed(int limit) {
        return jdbc.sql("""
                update outbox_message set processed_at = null
                where id in (select id from outbox_message
                             where processed_at is not null
                             order by id desc limit :limit)
                """)
                .param("limit", limit)
                .update();
    }

    /**
     * Перестроение модели чтения: все когда-либо доставленные сообщения данного типа
     * ставятся в очередь заново. Outbox хранит историю, поэтому потерянную аналитику
     * можно восстановить из PostgreSQL без отдельного механизма.
     */
    @Transactional
    public int requeueAll(String eventType) {
        return jdbc.sql("update outbox_message set processed_at = null where event_type = :type and processed_at is not null")
                .param("type", eventType)
                .update();
    }
}
