package ru.fastfood.shared.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый класс корня агрегата: копит события, возникшие при выполнении команды.
 * Прикладной сервис забирает их после сохранения и публикует.
 */
public abstract class AggregateRoot {

    private final List<DomainEvent> pendingEvents = new ArrayList<>();

    /** Номер версии для оптимистической блокировки; 0 — агрегат ещё не сохранён. */
    private long version;

    protected AggregateRoot(long version) {
        this.version = version;
    }

    protected void raise(DomainEvent event) {
        pendingEvents.add(event);
    }

    public List<DomainEvent> pullEvents() {
        List<DomainEvent> events = List.copyOf(pendingEvents);
        pendingEvents.clear();
        return events;
    }

    public long version() {
        return version;
    }

    /** Вызывается хранилищем после успешной записи. */
    public void markSaved(long newVersion) {
        this.version = newVersion;
    }

    protected static void require(boolean condition, String message) {
        if (!condition) {
            throw new BusinessRuleViolation(message);
        }
    }
}
