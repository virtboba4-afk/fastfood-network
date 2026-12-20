package ru.fastfood.shared.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SharedConfig {

    @Bean
    public DemoClock restaurantClock(RestaurantProperties properties) {
        return new DemoClock(properties.zone());
    }
}
