package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Сданный багаж: бирки по билетам. Вес ядро не проверяет — ни знак, ни норму: какие веса передали, на такие и
 * повесит бирки. Сведения о багаже — дорогое обращение.
 */
public final class Baggage {

    /** Бирка: номер бирки (10 цифр), билет, вес места в килограммах. */
    public record Tag(String number, String ticket, BigDecimal kilos) {}

    private final List<Tag> tags = new CopyOnWriteArrayList<>();
    private final AtomicLong numbers = new AtomicLong(555_100_001L);
    private final CallLog log;

    public Baggage(CallLog log) { this.log = log; }

    /** Для проверки: уже сданное место. */
    public Baggage put(Tag tag) { tags.add(tag); return this; }

    /** Сдать багаж билета: по бирке на каждый вес, в порядке списка. Журнал: {@code bag-drop <билет> <мест>}. */
    public List<Tag> drop(String ticket, List<BigDecimal> kilos) {
        List<BigDecimal> weights = Tables.copy(kilos);
        log.add("bag-drop " + ticket + " " + weights.size());
        List<Tag> added = new ArrayList<>();
        for (BigDecimal weight : weights) {
            Tag tag = new Tag("0" + numbers.getAndIncrement(), ticket, weight);
            tags.add(tag);
            added.add(tag);
        }
        return List.copyOf(added);
    }

    /** Бирки билета, в порядке сдачи. Журнал: {@code bags <билет>}. */
    public List<Tag> tags(String ticket) {
        log.add("bags " + ticket);
        return tags.stream().filter(t -> Objects.equals(t.ticket(), ticket)).toList();
    }
}
