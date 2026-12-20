-- Transactional Outbox: события, которые нужно доставить за пределы PostgreSQL (в ClickHouse).
-- Строка пишется в той же транзакции, что и изменение агрегата, поэтому
-- подтверждённая операция и её событие сохраняются вместе или не сохраняются вовсе.
create table outbox_message (
    id              bigserial    primary key,
    event_type      varchar(100) not null,
    aggregate_id    varchar(100) not null,
    payload         jsonb        not null,
    occurred_at     timestamptz  not null,
    created_at      timestamptz  not null default now(),
    processed_at    timestamptz,
    attempts        integer      not null default 0,
    last_attempt_at timestamptz,
    last_error      text
);

-- Фоновый обработчик выбирает только необработанные сообщения по порядку
create index outbox_message_pending_idx on outbox_message (id) where processed_at is null;
