package ru.fastfood.shared.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Фоновая доставка сообщений из outbox получателям (проекция в ClickHouse).
 *
 * <ul>
 *   <li>Выявление изменений: необработанные строки outbox (processed_at is null), по порядку id.</li>
 *   <li>Повторы: при ошибке сообщение остаётся необработанным, счётчик попыток растёт,
 *       следующий цикл повторит доставку.</li>
 *   <li>Восстановление после сбоя: пока получатель недоступен, сообщения копятся;
 *       после восстановления доставляются автоматически, ничего не теряется.</li>
 *   <li>FOR UPDATE SKIP LOCKED: два экземпляра обработчика не возьмут одно сообщение одновременно.</li>
 * </ul>
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final Map<String, OutboxMessageHandler> handlers;
    private final OutboxProperties properties;

    public OutboxRelay(JdbcClient jdbc, TransactionTemplate tx, List<OutboxMessageHandler> handlers,
                       OutboxProperties properties) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.handlers = handlers.stream()
                .collect(Collectors.toMap(OutboxMessageHandler::eventType, Function.identity()));
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${fastfood.outbox.poll-interval-ms:2000}",
            initialDelayString = "${fastfood.outbox.poll-interval-ms:2000}")
    public void relayScheduled() {
        if (properties.enabled()) {
            relay();
        }
    }

    /** Один цикл доставки. Возвращает число успешно доставленных сообщений. */
    public int relay() {
        Integer delivered = tx.execute(status -> {
            List<OutboxMessage> batch = jdbc.sql("""
                    select id, event_type, aggregate_id, payload::text as payload, occurred_at, attempts
                    from outbox_message
                    where processed_at is null
                    order by id
                    limit :limit
                    for update skip locked
                    """)
                    .param("limit", properties.batchSize())
                    .query((rs, n) -> new OutboxMessage(
                            rs.getLong("id"),
                            rs.getString("event_type"),
                            rs.getString("aggregate_id"),
                            rs.getString("payload"),
                            rs.getTimestamp("occurred_at").toInstant(),
                            rs.getInt("attempts")))
                    .list();

            int ok = 0;
            for (OutboxMessage message : batch) {
                OutboxMessageHandler handler = handlers.get(message.eventType());
                try {
                    if (handler == null) {
                        throw new IllegalStateException("Нет обработчика для " + message.eventType());
                    }
                    handler.handle(message);
                    markProcessed(message.id());
                    ok++;
                } catch (Exception e) {
                    // Получатель недоступен: фиксируем попытку и прекращаем цикл,
                    // остальные сообщения будут доставлены по порядку в следующий раз.
                    markFailed(message.id(), e);
                    log.warn("Доставка сообщения outbox #{} ({}) не удалась: {}",
                            message.id(), message.eventType(), e.toString());
                    break;
                }
            }
            return ok;
        });
        return delivered == null ? 0 : delivered;
    }

    private void markProcessed(long id) {
        jdbc.sql("""
                update outbox_message
                set processed_at = :now, attempts = attempts + 1, last_attempt_at = :now, last_error = null
                where id = :id
                """)
                .param("now", Timestamp.from(Instant.now()))
                .param("id", id)
                .update();
    }

    private void markFailed(long id, Exception e) {
        String error = e.getClass().getSimpleName() + ": " + e.getMessage();
        jdbc.sql("""
                update outbox_message
                set attempts = attempts + 1, last_attempt_at = :now, last_error = :error
                where id = :id
                """)
                .param("now", Timestamp.from(Instant.now()))
                .param("error", error.length() > 1000 ? error.substring(0, 1000) : error)
                .param("id", id)
                .update();
    }
}
