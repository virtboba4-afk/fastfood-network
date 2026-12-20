package ru.fastfood.purchasing.adapter.supplier;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.purchasing.application.port.SupplierGateway;

import tools.jackson.databind.json.JsonMapper;

/**
 * Имитатор системы поставщика. Принимает заказ во «входящие» поставщика;
 * повтор с тем же ключом не создаёт новый заказ, а только увеличивает счётчик попыток.
 */
@Component
class SimulatedSupplierGateway implements SupplierGateway {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final SupplierOutageSwitch outage;

    SimulatedSupplierGateway(JdbcClient jdbc, JsonMapper json, SupplierOutageSwitch outage) {
        this.jdbc = jdbc;
        this.json = json;
        this.outage = outage;
    }

    @Override
    public void submit(String submissionKey, String supplierId, List<SupplyLine> lines) {
        if (outage.isDown()) {
            throw new SupplierUnavailable("Система поставщика не отвечает — заказ не отправлен, повторите позже");
        }
        jdbc.sql("""
                insert into supplier_inbox (submission_key, supplier_id, payload, received_at)
                values (:key, :supplier, cast(:payload as jsonb), :at)
                on conflict (submission_key) do update set attempts = supplier_inbox.attempts + 1
                """)
                .param("key", submissionKey)
                .param("supplier", supplierId)
                .param("payload", json.writeValueAsString(lines))
                .param("at", Timestamp.from(Instant.now()))
                .update();
    }
}
