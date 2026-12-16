package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Сдача старого смартфона в зачёт новой покупки: оценка устройства по IMEI и состоянию. */
public final class TradeIn {

    /** Состояние устройства: отличное, хорошее, удовлетворительное, сломано. */
    public enum Condition { EXCELLENT, GOOD, FAIR, BROKEN }

    /** Запрос на сдачу: номер, IMEI, состояние, снимки, оценка магазина, открыт ли, когда подан. */
    public record Request(long id, String imei, Condition condition, List<String> photos, BigDecimal offer, boolean open,
                          Instant at) {
        public Request { photos = List.copyOf(photos); }
    }

    private final Map<Long, Request> requests = new ConcurrentHashMap<>();
    private final Map<Condition, BigDecimal> offers = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(4_001);
    private final CallLog log;
    private final Clock clock;

    public TradeIn(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: сколько магазин даёт за устройство в таком состоянии (не задано — 0). */
    public TradeIn offer(Condition condition, BigDecimal amount) { offers.put(condition, amount); return this; }

    /** Для проверки: положить запрос как есть. */
    public TradeIn put(Request r) { requests.put(r.id(), r); return this; }

    /**
     * Подать запрос: ядро оценивает устройство и открывает новый запрос — каждый вызов новая оценка, даже на тот же
     * IMEI. Журнал: {@code trade-in 356938035643809}.
     */
    public Request submit(String imei, Condition condition, List<String> photos) {
        log.add("trade-in " + imei);
        Request r = new Request(ids.getAndIncrement(), imei, condition, photos,
                offers.getOrDefault(condition, new BigDecimal("0.00")), true, clock.instant());
        requests.put(r.id(), r);
        return r;
    }

    /** Открытый запрос на этот IMEI (последний поданный); нет — пусто. Журнал: {@code trade-in-open 356938035643809}. */
    public Optional<Request> openFor(String imei) {
        log.add("trade-in-open " + imei);
        return requests.values().stream().filter(r -> r.open() && r.imei().equals(imei))
                .max(Comparator.comparingLong(Request::id));
    }

    /** Запрос по номеру; нет — {@link NotFound} {@code TRADE_IN}. Журнал: {@code trade-in-request 4001}. */
    public Request request(long id) {
        log.add("trade-in-request " + id);
        return request0(id);
    }

    /** Закрыть запрос (сделка состоялась или покупатель отказался). Журнал: {@code trade-in-close 4001}. */
    public synchronized Request close(long id) {
        log.add("trade-in-close " + id);
        Request r = request0(id);
        Request closed = new Request(r.id(), r.imei(), r.condition(), r.photos(), r.offer(), false, r.at());
        requests.put(id, closed);
        return closed;
    }

    private Request request0(long id) {
        Request r = requests.get(id);
        if (r == null) throw new NotFound(NotFound.Kind.TRADE_IN, id);
        return r;
    }
}
