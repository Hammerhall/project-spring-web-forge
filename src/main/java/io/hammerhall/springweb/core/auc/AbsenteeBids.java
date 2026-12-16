package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Заочные поручения: клиент поручает дому ставить за него до максимума. Ядро записывает поручение как есть —
 * максимум против старта и шага, часы торгов и повторы не проверяет: каждый {@link #place} — новое поручение.
 */
public final class AbsenteeBids {

    /** Поручение: лот, клиент, максимум, откуда пришло ({@code site}, {@code phone}, {@code partner}…), версия. */
    public record AbsenteeBid(long id, int lot, long client, Money max, String channel, Instant at, long version) {}

    private final Map<Long, AbsenteeBid> bids = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(20_001);
    private final CallLog log;
    private final AuctionClock clock;

    public AbsenteeBids(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить поручение. */
    public synchronized AbsenteeBids put(AbsenteeBid b) {
        bids.put(b.id(), b);
        ids.updateAndGet(next -> Math.max(next, b.id() + 1));
        return this;
    }

    /** Новое поручение. */
    public AbsenteeBid place(int lot, long client, Money max, String channel) {
        log.add("absentee-place " + lot + " " + client + " " + max + " " + channel);
        AbsenteeBid b = new AbsenteeBid(ids.getAndIncrement(), lot, client, max, channel, clock.now(), 1);
        bids.put(b.id(), b);
        return b;
    }

    /** Поручение по номеру. Нет — {@link AbsenteeBidNotFound}. */
    public AbsenteeBid bid(long id) {
        log.add("absentee " + id);
        return find(id);
    }

    /** Новый максимум поручения: версия +1. */
    public synchronized AbsenteeBid amend(long id, Money max) {
        log.add("absentee-amend " + id + " " + max);
        AbsenteeBid b = find(id);
        AbsenteeBid next = new AbsenteeBid(id, b.lot(), b.client(), max, b.channel(), b.at(), b.version() + 1);
        bids.put(id, next);
        return next;
    }

    /** Отменить поручение. */
    public AbsenteeBid cancel(long id) {
        log.add("absentee-cancel " + id);
        AbsenteeBid b = bids.remove(id);
        if (b == null) throw new AbsenteeBidNotFound(id);
        return b;
    }

    /** Поручения на лот по номеру. */
    public List<AbsenteeBid> ofLot(int lot) {
        log.add("absentee-of-lot " + lot);
        return bids.values().stream().filter(b -> b.lot() == lot).sorted(Comparator.comparingLong(AbsenteeBid::id)).toList();
    }

    /** Поручения клиента по номеру. */
    public List<AbsenteeBid> ofClient(long client) {
        log.add("absentee-of-client " + client);
        return bids.values().stream().filter(b -> b.client() == client)
                .sorted(Comparator.comparingLong(AbsenteeBid::id)).toList();
    }

    private AbsenteeBid find(long id) {
        AbsenteeBid b = bids.get(id);
        if (b == null) throw new AbsenteeBidNotFound(id);
        return b;
    }
}
