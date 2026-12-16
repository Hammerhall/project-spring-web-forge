package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Представительства авиакомпании по странам. */
public final class Markets {

    private final Map<String, Market> markets = new ConcurrentHashMap<>();
    private final CallLog log;

    public Markets(CallLog log) { this.log = log; }

    /** Для проверки: положить представительство. */
    public Markets put(Market market) { markets.put(market.country(), market); return this; }

    /** Представительство в стране; нет — {@link MarketNotFound}. Журнал: {@code market <страна>}. */
    public Market market(String country) {
        log.add("market " + country);
        Market market = Tables.find(markets, country);
        if (market == null) throw new MarketNotFound(country);
        return market;
    }
}
