package ru.fastfood.inventory.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.fastfood.inventory.application.port.StockItemRepository;
import ru.fastfood.inventory.domain.StockItem;
import ru.fastfood.shared.application.DomainEventPublisher;
import ru.fastfood.shared.application.NotFound;
import ru.fastfood.shared.domain.Quantity;

/** Прикладной сервис Inventory: обработчики складских команд. */
@Service
@Transactional
public class InventoryService {

    private final StockItemRepository stock;
    private final DomainEventPublisher events;
    private final Clock clock;

    public InventoryService(StockItemRepository stock, DomainEventPublisher events, Clock clock) {
        this.stock = stock;
        this.events = events;
        this.clock = clock;
    }

    /**
     * ReceiveStock: оприходовать продукцию. Идемпотентно по ключу поступления.
     *
     * @return false, если поступление уже было оприходовано ранее
     */
    public boolean receiveStock(String productId, String receiptKey, Quantity quantity, LocalDate expiryDate) {
        StockItem item = load(productId);
        boolean received = item.receive(receiptKey, quantity, expiryDate, today(), clock.instant());
        if (received) {
            save(item);
        }
        return received;
    }

    /** Зарегистрировать расход по FEFO. */
    public void consume(String productId, Quantity quantity) {
        execute(productId, item -> item.consume(quantity, today(), clock.instant()));
    }

    /** Списать просроченные партии одного продукта. */
    public Quantity writeOffExpiredProducts(String productId) {
        StockItem item = load(productId);
        Quantity written = item.writeOffExpiredProducts(today(), clock.instant());
        save(item);
        return written;
    }

    /** Списать просрочку по всему складу. Возвращает число продуктов, по которым было списание. */
    public int writeOffAllExpiredProducts() {
        int affected = 0;
        for (StockItem item : stock.findAll()) {
            if (item.writeOffExpiredProducts(today(), clock.instant()).isPositive()) {
                save(item);
                affected++;
            }
        }
        return affected;
    }

    public void takeInventory(String productId, Quantity counted) {
        execute(productId, item -> item.takeInventory(counted, clock.instant()));
    }

    public void adjustInventory(String productId, LocalDate surplusExpiryDate) {
        execute(productId, item -> item.adjustInventory(surplusExpiryDate, today(), clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<StockItem> all() {
        return stock.findAll();
    }

    @Transactional(readOnly = true)
    public StockItem get(String productId) {
        return load(productId);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    private void execute(String productId, Consumer<StockItem> command) {
        StockItem item = load(productId);
        command.accept(item);
        save(item);
    }

    private void save(StockItem item) {
        stock.save(item);
        events.publish(item.pullEvents());
    }

    private StockItem load(String productId) {
        return stock.findById(productId)
                .orElseThrow(() -> new NotFound("Продукт «" + productId + "» не учитывается на складе"));
    }
}
