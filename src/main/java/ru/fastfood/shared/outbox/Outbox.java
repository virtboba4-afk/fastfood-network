package ru.fastfood.shared.outbox;

import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * Запись события в outbox. Propagation.MANDATORY: вызов вне транзакции команды
 * запрещён — иначе событие могло бы сохраниться без операции или наоборот.
 */
@Component
public class Outbox {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public Outbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String eventType, String aggregateId, Object payload, Instant occurredAt) {
        jdbc.sql("""
                insert into outbox_message (event_type, aggregate_id, payload, occurred_at)
                values (:type, :aggregateId, cast(:payload as jsonb), :occurredAt)
                """)
                .param("type", eventType)
                .param("aggregateId", aggregateId)
                .param("payload", json.writeValueAsString(payload))
                .param("occurredAt", java.sql.Timestamp.from(occurredAt))
                .update();
    }
}
