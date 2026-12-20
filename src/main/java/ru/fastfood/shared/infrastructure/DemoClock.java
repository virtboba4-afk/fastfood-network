package ru.fastfood.shared.infrastructure;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Часы ресторана. Идут как обычные, но дату можно
 * сдвинуть вперёд (например, чтобы партия стала просроченной), не дожидаясь дней.
 */
public class DemoClock extends Clock {

    private final ZoneId zone;
    private final AtomicReference<Duration> offset;

    public DemoClock(ZoneId zone) {
        this(zone, new AtomicReference<>(Duration.ZERO));
    }

    private DemoClock(ZoneId zone, AtomicReference<Duration> offset) {
        this.zone = zone;
        this.offset = offset;
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
        return new DemoClock(newZone, offset);
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(offset.get());
    }

    public void shiftDays(int days) {
        offset.updateAndGet(current -> current.plusDays(days));
    }

    public void reset() {
        offset.set(Duration.ZERO);
    }

    public long offsetDays() {
        return offset.get().toDays();
    }
}
