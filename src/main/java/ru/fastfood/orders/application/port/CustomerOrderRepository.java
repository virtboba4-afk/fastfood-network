package ru.fastfood.orders.application.port;

import java.util.List;
import java.util.Optional;

import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.CustomerOrderStatus;

/** Выходной порт: хранилище агрегатов «Заказ посетителя». */
public interface CustomerOrderRepository {

    long nextId();

    Optional<CustomerOrder> findById(long id);

    /**
     * Сохраняет агрегат с проверкой версии.
     *
     * @throws ru.fastfood.shared.application.ConcurrencyConflict если заказ изменён параллельно
     */
    void save(CustomerOrder order);

    List<CustomerOrder> findByStatuses(List<CustomerOrderStatus> statuses);

    List<CustomerOrder> findRecent(int limit);
}
