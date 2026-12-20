package ru.fastfood.analytics.adapter.outbox;

import org.springframework.stereotype.Component;

import ru.fastfood.analytics.application.CompletedOrderFact;
import ru.fastfood.analytics.application.CompletedOrdersProjector;
import ru.fastfood.shared.outbox.OutboxMessage;
import ru.fastfood.shared.outbox.OutboxMessageHandler;

import tools.jackson.databind.json.JsonMapper;

/** Доставка факта выдачи из outbox в модель чтения. */
@Component
class CustomerOrderCompletedDelivery implements OutboxMessageHandler {

    private final CompletedOrdersProjector projector;
    private final JsonMapper json;

    CustomerOrderCompletedDelivery(CompletedOrdersProjector projector, JsonMapper json) {
        this.projector = projector;
        this.json = json;
    }

    @Override
    public String eventType() {
        return CustomerOrderCompletedOutboxWriter.EVENT_TYPE;
    }

    @Override
    public void handle(OutboxMessage message) {
        projector.project(json.readValue(message.payload(), CompletedOrderFact.class));
    }
}
