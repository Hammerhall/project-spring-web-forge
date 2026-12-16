package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Особое питание в брони: меню рейса (коды блюд, {@code "VGML"}, {@code "KSML"}), заказ, замена и отказ — по одному
 * блюду на пассажира. Заказ открыт, пока часы ядра не позже срока: вылет минус {@code closesBefore}; ровно в срок —
 * ещё можно.
 *
 * <p>Отказы — по порядку проверки: брони нет — {@link BookingNotFound}; пассажира нет — {@link PassengerNotFound};
 * срок прошёл — {@link MealOrderClosed}; блюда нет в меню — {@link UnknownMeal}; заказ уже есть —
 * {@link MealAlreadyOrdered}; заказа нет — {@link MealNotOrdered}.
 */
public final class Meals {

    /** Блюдо меню: код и название. */
    public record Dish(String code, String name) {}

    /** Заказ: бронь, пассажир (с 1), код блюда. */
    public record Order(String pnr, int passenger, String code) {}

    private static final class Trip {
        final int passengers;
        final Instant departure;
        final List<Dish> menu;
        final Map<Integer, Order> orders = new TreeMap<>();

        Trip(int passengers, Instant departure, List<Dish> menu) {
            this.passengers = passengers; this.departure = departure; this.menu = menu;
        }
    }

    private final Map<String, Trip> trips = new HashMap<>();
    private final CallLog log;
    private final Clock clock;
    private final Duration closesBefore;

    public Meals(CallLog log, Clock clock, Duration closesBefore) {
        this.log = log; this.clock = clock; this.closesBefore = closesBefore;
    }

    /** Для проверки: бронь на {@code passengers} пассажиров, вылет и меню рейса. */
    public synchronized Meals booking(String pnr, int passengers, Instant departure, Dish... menu) {
        trips.put(pnr, new Trip(passengers, departure, List.of(menu)));
        return this;
    }

    /** Меню рейса брони. Журнал: {@code menu <бронь>}. */
    public synchronized List<Dish> menu(String pnr) {
        log.add("menu " + pnr);
        return trip(pnr).menu;
    }

    /** Срок заказа: вылет минус {@code closesBefore}. Журнал: {@code meal-deadline <бронь>}. */
    public synchronized Instant deadline(String pnr) {
        log.add("meal-deadline " + pnr);
        return trip(pnr).departure.minus(closesBefore);
    }

    /** Заказы брони по пассажирам. Журнал: {@code meals <бронь>}. */
    public synchronized List<Order> orders(String pnr) {
        log.add("meals " + pnr);
        return trip(pnr).orders.values().stream().sorted(Comparator.comparingInt(Order::passenger)).toList();
    }

    /** Заказать блюдо пассажиру. Журнал: {@code meal-order <бронь> <пассажир> <код>}. */
    public synchronized Order order(String pnr, int passenger, String code) {
        log.add("meal-order " + pnr + " " + passenger + " " + code);
        Trip trip = open(pnr, passenger);
        dish(trip, code);
        if (trip.orders.containsKey(passenger)) throw new MealAlreadyOrdered(pnr, passenger);
        Order order = new Order(pnr, passenger, code);
        trip.orders.put(passenger, order);
        return order;
    }

    /** Заменить блюдо пассажира. Журнал: {@code meal-change <бронь> <пассажир> <код>}. */
    public synchronized Order change(String pnr, int passenger, String code) {
        log.add("meal-change " + pnr + " " + passenger + " " + code);
        Trip trip = open(pnr, passenger);
        dish(trip, code);
        if (!trip.orders.containsKey(passenger)) throw new MealNotOrdered(pnr, passenger);
        Order order = new Order(pnr, passenger, code);
        trip.orders.put(passenger, order);
        return order;
    }

    /** Отказаться от блюда пассажира. Журнал: {@code meal-cancel <бронь> <пассажир>}. */
    public synchronized void cancel(String pnr, int passenger) {
        log.add("meal-cancel " + pnr + " " + passenger);
        Trip trip = open(pnr, passenger);
        if (trip.orders.remove(passenger) == null) throw new MealNotOrdered(pnr, passenger);
    }

    private Trip trip(String pnr) {
        Trip trip = trips.get(pnr);
        if (trip == null) throw new BookingNotFound(pnr);
        return trip;
    }

    private Trip open(String pnr, int passenger) {
        Trip trip = trip(pnr);
        if (passenger < 1 || passenger > trip.passengers) throw new PassengerNotFound(pnr, passenger);
        Instant deadline = trip.departure.minus(closesBefore);
        if (clock.instant().isAfter(deadline)) throw new MealOrderClosed(deadline);
        return trip;
    }

    private static void dish(Trip trip, String code) {
        if (trip.menu.stream().noneMatch(d -> d.code().equals(code))) throw new UnknownMeal(code);
    }
}
