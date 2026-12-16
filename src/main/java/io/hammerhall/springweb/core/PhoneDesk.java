package io.hammerhall.springweb.core;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Ставки по телефону: оператор передаёт ставку клиента. Отказы — исключениями {@link AuctionRefusal}. */
public final class PhoneDesk {

    public record PhoneBid(long id, int lot, String client, Money amount) {}

    private final Map<Integer, Money> minimumByLot = new ConcurrentHashMap<>();
    private final Set<Integer> withdrawn = ConcurrentHashMap.newKeySet();
    private final Set<String> registered = ConcurrentHashMap.newKeySet();
    private final CallLog log;
    private final AtomicLong ids = new AtomicLong(9001);

    public PhoneDesk(CallLog log) { this.log = log; }

    /** Для проверки: лот и наименьшая годная ставка. */
    public PhoneDesk lot(int lot, Money minimum) { minimumByLot.put(lot, minimum); return this; }
    public PhoneDesk withdraw(int lot) { withdrawn.add(lot); return this; }
    public PhoneDesk register(String client) { registered.add(client); return this; }

    public PhoneBid place(int lot, String client, Money amount) {
        log.add("place " + lot + " " + client + " " + amount);
        Money min = minimumByLot.get(lot);
        if (min == null) throw new LotNotFound(lot);
        if (withdrawn.contains(lot)) throw new LotWithdrawn(lot);
        if (!registered.contains(client)) throw new NotRegistered(client);
        if (amount.isLessThan(min)) throw new BelowIncrement(min);
        return new PhoneBid(ids.getAndIncrement(), lot, client, amount);
    }
}
