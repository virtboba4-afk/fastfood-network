package ru.fastfood.purchasing.application.port;

import java.util.List;

import ru.fastfood.purchasing.api.SupplyLine;

/**
 * Выходной порт к внешней системе поставщика.
 * Реализация заменяема: имитатор, HTTP-клиент реального поставщика, тестовая заглушка.
 */
public interface  SupplierGateway {

    /**
     * Передать заказ поставщику. Повтор с тем же ключом не должен создавать второй заказ.
     *
     * @throws SupplierUnavailable если система поставщика недоступна; заказ при этом не считается отправленным
     */
    void submit(String submissionKey, String supplierId, List<SupplyLine> lines);

    class SupplierUnavailable extends RuntimeException {
        public SupplierUnavailable(String message) {
            super(message);
        }
    }
}
