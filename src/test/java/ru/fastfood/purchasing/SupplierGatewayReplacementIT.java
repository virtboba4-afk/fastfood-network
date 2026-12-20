package ru.fastfood.purchasing;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import ru.fastfood.purchasing.api.SupplyLine;
import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.domain.Quantity;
import ru.fastfood.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Заменяемость внешней интеграции: адаптер системы поставщика подменяется другой реализацией
 * порта SupplierGateway, прикладной код и домен при этом не меняются.
 */
@Import(SupplierGatewayReplacementIT.RecordingGatewayConfig.class)
class SupplierGatewayReplacementIT extends IntegrationTest {

    static class RecordingGateway implements SupplierGateway {
        final List<String> submitted = new ArrayList<>();

        @Override
        public void submit(String submissionKey, String supplierId, List<SupplyLine> lines) {
            submitted.add(submissionKey + " → " + supplierId + " " + lines.size() + " стр.");
        }
    }

    @TestConfiguration
    static class RecordingGatewayConfig {
        @Bean
        @Primary
        RecordingGateway recordingGateway() {
            return new RecordingGateway();
        }
    }

    @Autowired PurchasingService purchasing;
    @Autowired RecordingGateway gateway;

    @Test
    void purchasingWorksWithAnotherSupplierAdapter() {
        long orderId = purchasing.createSupplyOrder("FRESH");
        purchasing.addLine(orderId, "LETTUCE", Quantity.of(4));
        purchasing.sendSupplyOrder(orderId);

        assertThat(gateway.submitted).containsExactly("supply-order-" + orderId + " → FRESH 1 стр.");
        assertThat(purchasing.supplyOrder(orderId).status()).isEqualTo(SupplyOrderStatus.SENT);
    }
}
