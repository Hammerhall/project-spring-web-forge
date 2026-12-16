package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Звонок комитенту, когда лот не дошёл до резерва: комитент решает — продать по последней ставке или оставить
 * резерв (лот не продан). Решение по лоту одно.
 */
public final class ReserveDesk {

    public enum Verdict {
        /** Продать по последней ставке, ниже резерва. */
        SELL,
        /** Оставить резерв: лот не продан. */
        KEEP_RESERVE
    }

    public record Decision(int lot, Verdict verdict, Instant at) {}

    private final Map<Integer, Decision> decisions = new ConcurrentHashMap<>();
    private final CallLog log;
    private final AuctionClock clock;

    public ReserveDesk(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Записать решение комитента. Уже решено — {@link AlreadyDecided} с прежним решением. */
    public synchronized Decision decide(int lot, Verdict verdict) {
        log.add("reserve-decide " + lot + " " + verdict);
        Decision before = decisions.get(lot);
        if (before != null) throw new AlreadyDecided(lot, before.verdict());
        Decision d = new Decision(lot, verdict, clock.now());
        decisions.put(lot, d);
        return d;
    }

    /** Решение по лоту, если есть. */
    public Optional<Decision> decision(int lot) {
        log.add("reserve-decision " + lot);
        return Optional.ofNullable(decisions.get(lot));
    }
}
