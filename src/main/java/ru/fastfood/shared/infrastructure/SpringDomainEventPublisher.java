package ru.fastfood.shared.infrastructure;

import java.util.Collection;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import ru.fastfood.shared.application.DomainEventPublisher;
import ru.fastfood.shared.domain.DomainEvent;

/**
 * Адаптер порта публикации: доставляет события подписчикам внутри приложения
 * синхронно, в текущей транзакции. Если подписчик бросит исключение,
 * откатится вся команда — включая изменения агрегата.
 */
@Component
class SpringDomainEventPublisher implements DomainEventPublisher {

    private final ApplicationEventPublisher publisher;

    SpringDomainEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(Collection<? extends DomainEvent> events) {
        events.forEach(publisher::publishEvent);
    }
}
