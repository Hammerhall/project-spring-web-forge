package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Происхождение вещи лота: мастер и цепочка владельцев. Ядро хранит цепочку, как её прислали. */
public final class Provenance {

    /** Мастер: имя и годы жизни ({@code null} — неизвестно). */
    public record MakerRef(String name, Integer born, Integer died) {}

    /** Владелец и годы владения ({@code null} — неизвестно). */
    public record Owner(String name, Integer from, Integer to) {}

    public record Chain(int lot, MakerRef maker, List<Owner> owners, Instant at) {}

    private final Map<Integer, Chain> chains = new ConcurrentHashMap<>();
    private final CallLog log;
    private final AuctionClock clock;

    public Provenance(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Записать происхождение лота (заменяет прежнее). */
    public Chain save(int lot, MakerRef maker, List<Owner> owners) {
        log.add("provenance-save " + lot);
        Chain c = new Chain(lot, maker, owners == null ? List.of() : List.copyOf(owners), clock.now());
        chains.put(lot, c);
        return c;
    }

    /** Происхождение лота, если записано. */
    public Optional<Chain> chain(int lot) {
        log.add("provenance " + lot);
        return Optional.ofNullable(chains.get(lot));
    }
}
