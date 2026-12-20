package ru.fastfood.purchasing.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.purchasing.domain.SupplyOrder;

public interface SupplyOrderRepository {

    long nextId();

    Optional<SupplyOrder> findById(long id);

    void save(SupplyOrder order);

    List<SupplyOrder> findRecent(int limit);
}
