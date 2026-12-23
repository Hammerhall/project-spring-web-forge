package io.hammerhall.springweb.core.air;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Служба регистрации у стойки: по рейсу и билету выдаёт посадочный — место и выход у пассажира уже есть. */
public final class CheckInDesk {

    /**
     * Посадочный у стойки.
     *
     * @param flight рейс, {@code "SU1402"}
     * @param ticket номер билета
     * @param seat   место, {@code "12A"}
     * @param gate   выход на посадку, {@code "B7"}
     */
    public record Slip(String flight, String ticket, String seat, String gate) {}

    private final Map<String, Slip> passengers = new ConcurrentHashMap<>();
    private final Set<String> closed = ConcurrentHashMap.newKeySet();
    private final Set<String> registered = ConcurrentHashMap.newKeySet();

    /** Пассажир рейса: билет, место, выход; тот же билет — замена. */
    public CheckInDesk passenger(String flight, String ticket, String seat, String gate) {
        passengers.put(ticket, new Slip(flight, ticket, seat, gate));
        return this;
    }

    /** Регистрация на рейс закончилась. */
    public CheckInDesk close(String flight) { closed.add(flight); return this; }

    /**
     * Зарегистрировать пассажира. Регистрация на рейс закончилась — {@link CheckInClosed}; билет не на этот рейс (или
     * такого билета нет) — {@link OtherFlightTicket}.
     */
    public Slip register(String flight, String ticket) {
        if (closed.contains(flight)) throw new CheckInClosed(flight);
        Slip slip = passengers.get(ticket);
        if (slip == null || !slip.flight().equals(flight)) throw new OtherFlightTicket(ticket, flight);
        registered.add(ticket);
        return slip;
    }

    /** Зарегистрирован ли билет. */
    public boolean registered(String ticket) { return registered.contains(ticket); }
}
