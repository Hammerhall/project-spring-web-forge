package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/** Сеть маршрутов авиакомпании — в том порядке, в каком маршруты открывали. */
public final class RouteNetwork {

    private final List<Route> routes = new CopyOnWriteArrayList<>();
    private final CallLog log;

    public RouteNetwork(CallLog log) { this.log = log; }

    /** Для проверки: открыть маршрут. */
    public RouteNetwork put(Route route) { routes.add(route); return this; }

    /** Все маршруты. Журнал: {@code routes all}. */
    public List<Route> routes() {
        log.add("routes all");
        return List.copyOf(routes);
    }

    /** Маршруты из аэропорта; из такого аэропорта не летаем — пусто. Журнал: {@code routes from <код>}. */
    public List<Route> from(String airport) {
        log.add("routes from " + airport);
        return routes.stream().filter(r -> Objects.equals(r.from(), airport)).toList();
    }
}
