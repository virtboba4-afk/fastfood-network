package ru.fastfood.shared.outbox;

/**
 * Получатель сообщений из outbox. Доставка «как минимум один раз»: одно и то же
 * сообщение может прийти повторно (сбой после записи, ручной повтор), поэтому
 * обработчик обязан быть идемпотентным.
 */
public interface OutboxMessageHandler {

    String eventType();

    void handle(OutboxMessage message) throws Exception;
}
