package ru.fastfood.analytics.adapter.clickhouse;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fastfood.clickhouse")
public record ClickHouseProperties(String url, String username, String password) {
}
