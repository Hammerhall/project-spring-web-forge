package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Парк самолётов авиакомпании. */
public final class Fleet {

    private final Map<String, Aircraft> aircraft = new ConcurrentHashMap<>();
    private final CallLog log;

    public Fleet(CallLog log) { this.log = log; }

    /** Для проверки: положить борт. */
    public Fleet put(Aircraft plane) { aircraft.put(plane.registration(), plane); return this; }

    /** Борт по регистрационному номеру; нет — {@link AircraftNotFound}. Журнал: {@code aircraft <номер>}. */
    public Aircraft aircraft(String registration) {
        log.add("aircraft " + registration);
        Aircraft plane = Tables.find(aircraft, registration);
        if (plane == null) throw new AircraftNotFound(registration);
        return plane;
    }
}
