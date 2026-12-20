package ru.fastfood.shared.infrastructure;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("fastfood.restaurant")
public record RestaurantProperties(ZoneId zone) {

    public RestaurantProperties {
        if (zone == null) {
            zone = ZoneId.of("Europe/Moscow");
        }
    }
}
