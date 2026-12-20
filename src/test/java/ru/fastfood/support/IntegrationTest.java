package ru.fastfood.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.clickhouse.ClickHouseContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Базовый класс интеграционных тестов: настоящие PostgreSQL и ClickHouse в контейнерах
 * (общие на все тесты). Фоновый обработчик outbox выключен — тест вызывает цикл доставки сам.
 */
@SpringBootTest(properties = "fastfood.outbox.enabled=false")
public abstract class IntegrationTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");
    static final ClickHouseContainer CLICKHOUSE = new ClickHouseContainer("clickhouse/clickhouse-server:25.8-alpine");

    static {
        POSTGRES.start();
        CLICKHOUSE.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("fastfood.clickhouse.url", CLICKHOUSE::getJdbcUrl);
        registry.add("fastfood.clickhouse.username", CLICKHOUSE::getUsername);
        registry.add("fastfood.clickhouse.password", CLICKHOUSE::getPassword);
    }
}
