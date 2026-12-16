package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Лоты онлайн-торгов: стартовая цена и текущая — если ставки уже были. */
public final class OnlineLots {
    private record State(Money start, Money current) {}

    private final Map<Integer, State> lots = new ConcurrentHashMap<>();
    private final CallLog log;

    public OnlineLots(CallLog log) { this.log = log; }

    /** Для проверки: лот без ставок ({@code current == null}) или с текущей ценой. */
    public OnlineLots put(int lot, Money start, Money current) { lots.put(lot, new State(start, current)); return this; }

    public Money startPrice(int lot) { log.add("start " + lot); return state(lot).start(); }

    /** Текущая цена; ставок не было — пусто. */
    public Optional<Money> currentPrice(int lot) { log.add("current " + lot); return Optional.ofNullable(state(lot).current()); }

    private State state(int lot) {
        State s = lots.get(lot);
        if (s == null) throw new LotNotFound(lot);
        return s;
    }
}
