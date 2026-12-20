package ru.fastfood.analytics.application;

import java.util.List;

import org.springframework.stereotype.Service;

import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;

/**
 * CQRS, обновление модели чтения: переносит факты выдачи в CompletedOrdersStats.
 * Вызывается доставкой из outbox; повторный вызов с тем же фактом безопасен.
 */
@Service
public class CompletedOrdersProjector {

    private final CompletedOrdersReadModel readModel;

    public CompletedOrdersProjector(CompletedOrdersReadModel readModel) {
        this.readModel = readModel;
    }

    public void project(CompletedOrderFact fact) {
        readModel.upsert(List.of(fact));
    }

    public void projectAll(List<CompletedOrderFact> facts) {
        if (!facts.isEmpty()) {
            readModel.upsert(facts);
        }
    }
}
