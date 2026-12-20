package ru.fastfood.purchasing.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.purchasing.domain.Delivery;

public interface DeliveryRepository {

    long nextId();

    Optional<Delivery> findById(long id);

    Optional<Delivery> findBySupplyOrderId(long supplyOrderId);

    void save(Delivery delivery);

    List<Delivery> findRecent(int limit);
}
