package ru.fastfood.shared.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled      включён ли фоновый обработчик (в тестах выключается, цикл вызывается вручную)
 * @param pollIntervalMs период опроса outbox
 * @param batchSize    сколько сообщений обрабатывается за один цикл
 */
@ConfigurationProperties("fastfood.outbox")
public record OutboxProperties(Boolean enabled, Long pollIntervalMs, Integer batchSize) {

    public OutboxProperties {
        if (enabled == null) {
            enabled = true;
        }
        if (pollIntervalMs == null) {
            pollIntervalMs = 2000L;
        }
        if (batchSize == null) {
            batchSize = 100;
        }
    }
}
