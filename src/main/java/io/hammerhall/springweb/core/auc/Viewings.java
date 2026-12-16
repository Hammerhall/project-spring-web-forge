package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Частные показы лотов у специалиста. Каждый вызов {@link #book} — новая запись и новое приглашение специалисту:
 * ядро не узнаёт, что клиент уже записан.
 */
public final class Viewings {

    public record Viewing(long id, int lot, long client, Instant at) {}

    private final List<Viewing> viewings = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final AuctionClock clock;

    public Viewings(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: все записи на показ, как их сделало ядро. */
    public List<Viewing> all() { return List.copyOf(viewings); }

    /** Для проверки: сколько приглашений ушло специалистам (по одному на запись). */
    public int invitations() { return (int) ids.get() - 1; }

    /** Записать клиента на показ лота и пригласить специалиста. */
    public Viewing book(int lot, long client) {
        log.add("viewing-book " + lot + " " + client);
        Viewing v = new Viewing(ids.getAndIncrement(), lot, client, clock.now());
        viewings.add(v);
        return v;
    }

    /** Запись клиента на показ лота, если есть (первая). */
    public Optional<Viewing> booking(int lot, long client) {
        log.add("viewing " + lot + " " + client);
        return viewings.stream().filter(v -> v.lot() == lot && v.client() == client).findFirst();
    }

    /** Отменить все записи клиента на показ лота. Записей нет — {@link ViewingNotFound}. */
    public synchronized List<Viewing> cancel(int lot, long client) {
        log.add("viewing-cancel " + lot + " " + client);
        List<Viewing> own = viewings.stream().filter(v -> v.lot() == lot && v.client() == client).toList();
        if (own.isEmpty()) throw new ViewingNotFound(lot, client);
        viewings.removeAll(own);
        return own;
    }
}
