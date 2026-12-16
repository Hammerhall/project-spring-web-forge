package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Лист наблюдения покупателя: лоты, за которыми он следит, и порог оповещения (цена, после которой сообщить;
 * {@code null} — без порога). Лот в листе клиента — один раз.
 */
public final class Watchlist {

    public record Watch(long client, int lot, Money threshold, Instant since) {}

    private final Map<String, Watch> watches = new ConcurrentHashMap<>();
    private final CallLog log;
    private final AuctionClock clock;
    private final Lots lots;

    public Watchlist(CallLog log, AuctionClock clock, Lots lots) { this.log = log; this.clock = clock; this.lots = lots; }

    /** Для проверки: положить наблюдение. */
    public Watchlist put(Watch w) { watches.put(key(w.client(), w.lot()), w); return this; }

    /** Добавить лот. Нет лота — {@link LotNotFound}; уже в листе — {@link AlreadyWatching}. */
    public synchronized Watch add(long client, int lot, Money threshold) {
        log.add("watch-add " + client + " " + lot);
        lots.find(lot);
        if (watches.containsKey(key(client, lot))) throw new AlreadyWatching(client, lot);
        Watch w = new Watch(client, lot, threshold, clock.now());
        watches.put(key(client, lot), w);
        return w;
    }

    /** Наблюдение за лотом. Нет в листе — {@link NotWatching}. */
    public Watch watch(long client, int lot) {
        log.add("watch " + client + " " + lot);
        return find(client, lot);
    }

    /** Лист клиента в порядке добавления. */
    public List<Watch> lots(long client) {
        log.add("watchlist " + client);
        return watches.values().stream().filter(w -> w.client() == client)
                .sorted(Comparator.comparing(Watch::since).thenComparingInt(Watch::lot)).toList();
    }

    /** Следит ли клиент за лотом сейчас. */
    public boolean isWatching(long client, int lot) {
        log.add("watching " + client + " " + lot);
        return watches.containsKey(key(client, lot));
    }

    /** Кто следит за лотом сейчас. */
    public Set<Long> watchers(int lot) {
        log.add("watchers " + lot);
        return watches.values().stream().filter(w -> w.lot() == lot).map(Watch::client).collect(Collectors.toUnmodifiableSet());
    }

    /** Новый порог оповещения. Нет в листе — {@link NotWatching}. */
    public synchronized Watch threshold(long client, int lot, Money threshold) {
        log.add("watch-threshold " + client + " " + lot);
        Watch w = find(client, lot);
        Watch next = new Watch(client, lot, threshold, w.since());
        watches.put(key(client, lot), next);
        return next;
    }

    /** Убрать лот. Нет в листе — {@link NotWatching}. */
    public synchronized Watch remove(long client, int lot) {
        log.add("watch-remove " + client + " " + lot);
        Watch w = find(client, lot);
        watches.remove(key(client, lot));
        return w;
    }

    private Watch find(long client, int lot) {
        Watch w = watches.get(key(client, lot));
        if (w == null) throw new NotWatching(client, lot);
        return w;
    }

    private static String key(long client, int lot) { return client + "/" + lot; }
}
