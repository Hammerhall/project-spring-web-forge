package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Пересадки в бронях: где, каким рейсом прилёт и каким вылет, сколько минут между ними. */
public final class Connections {

    /**
     * Пересадка брони: аэропорт пересадки, рейс прилёта и местное время прилёта, рейс вылета и местное время вылета
     * (оба — по часам аэропорта пересадки), минут на пересадку.
     */
    public record Connection(String pnr, String airport, String inbound, LocalDateTime arrival, String outbound,
                             LocalDateTime departure, int minutes) {}

    private final Map<String, Connection> connections = new ConcurrentHashMap<>();
    private final CallLog log;

    public Connections(CallLog log) { this.log = log; }

    /** Для проверки: пересадка брони. */
    public Connections put(Connection connection) { connections.put(connection.pnr(), connection); return this; }

    /** Пересадка брони; брони с пересадкой нет — {@link BookingNotFound}. Журнал: {@code connection <бронь>}. */
    public Connection connection(String pnr) {
        log.add("connection " + pnr);
        Connection connection = Tables.find(connections, pnr);
        if (connection == null) throw new BookingNotFound(pnr);
        return connection;
    }
}
