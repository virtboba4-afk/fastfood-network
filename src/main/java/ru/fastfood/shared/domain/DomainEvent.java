package ru.fastfood.shared.domain;

import java.time.Instant;

/** Совершившийся бизнес-факт. */
public interface DomainEvent {

    Instant occurredAt();
}
