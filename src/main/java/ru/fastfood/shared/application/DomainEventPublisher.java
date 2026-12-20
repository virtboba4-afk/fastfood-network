package ru.fastfood.shared.application;

import java.util.Collection;

import ru.fastfood.shared.domain.DomainEvent;

/**
 * Порт публикации доменных событий. Подписчики (политики других контекстов,
 * запись в outbox) выполняются синхронно в той же транзакции, что и команда.
 */
public interface DomainEventPublisher {

    void publish(Collection<? extends DomainEvent> events);
}
