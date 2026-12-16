package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Сбои: рейс отменён, пассажирам броней предложены другой рейс или гостиница. Места по предложению общие для всех
 * броней, кому его предложили; каждая перемена мест уходит подписчикам сбоя.
 *
 * <p>Принятие ядро считает только по местам: срок предложения ({@link Offer#holdUntil()}) с часами не сверяет и
 * не помнит, сколько раз бронь уже выбирала. Каждый удачный {@link #accept} — новое занятое место.
 */
public final class Disruptions {

    /** Вид предложения. */
    public enum Kind { FLIGHT, HOTEL }

    /**
     * Предложение: номер, вид, рейс (номер в ядре и код; у гостиницы — {@code null}), гостиница (у рейса —
     * {@code null}), сколько мест осталось, до какого момента место держится за пассажиром.
     */
    public record Offer(String id, Kind kind, Long flightId, String flight, String hotel, int seatsLeft,
                        Instant holdUntil) {}

    /** Перемена: номер перемены по сбою, предложение после неё. */
    public record Change(long revision, Offer offer) {}

    /** Принятое предложение: номер, сбой, бронь, предложение, время по часам ядра. */
    public record Acceptance(long id, long disruption, String pnr, String offer, Instant at) {}

    private static final class Disruption {
        final Map<String, Offer> offers = new LinkedHashMap<>();
        final Map<String, List<String>> byBooking = new HashMap<>();
        final Listeners<Change> listeners = new Listeners<>();
        long revision;
    }

    private final Map<Long, Disruption> disruptions = new HashMap<>();
    private final ReadHook hook = new ReadHook();
    private final Object publishing = new Object();
    private final AtomicLong ids = new AtomicLong(50_001);
    private final CallLog log;
    private final Clock clock;

    public Disruptions(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: предложение брони; то же предложение другой брони — те же общие места. */
    public synchronized Disruptions offer(long disruption, String pnr, Offer offer) {
        Disruption d = disruptions.computeIfAbsent(disruption, x -> new Disruption());
        d.offers.putIfAbsent(offer.id(), offer);
        List<String> list = d.byBooking.computeIfAbsent(pnr, p -> new ArrayList<>());
        if (!list.contains(offer.id())) list.add(offer.id());
        return this;
    }

    /** Для проверки: по предложению осталось {@code seats} мест; подписчики сбоя узнают. */
    public Disruptions seats(long disruption, String offerId, int seats) {
        update(disruption, offerId, seats);
        return this;
    }

    /**
     * Предложения брони с местами на сейчас; сбоя нет — {@link DisruptionNotFound}, брони в нём нет —
     * {@link BookingNotFound}. Журнал: {@code offers-of <сбой> <бронь>}.
     */
    public List<Offer> offers(long disruption, String pnr) {
        log.add("offers-of " + disruption + " " + pnr);
        List<Offer> found;
        synchronized (this) {
            Disruption d = disruption(disruption);
            List<String> offered = Tables.find(d.byBooking, pnr);
            if (offered == null) throw new BookingNotFound(pnr);
            found = offered.stream().map(d.offers::get).toList();
        }
        hook.run();
        return found;
    }

    /**
     * Принять предложение: место занимается, подписчики сбоя узнают, сколько мест осталось. Предложения этой брони
     * нет — {@link OfferNotFound}; мест не осталось — {@link NoSeatsLeft}. Журнал: {@code accept <сбой> <бронь> <предложение>}.
     */
    public Acceptance accept(long disruption, String pnr, String offerId) {
        log.add("accept " + disruption + " " + pnr + " " + offerId);
        synchronized (publishing) {
            Change change;
            Disruption d;
            synchronized (this) {
                d = disruption(disruption);
                List<String> offered = Tables.find(d.byBooking, pnr);
                if (offered == null) throw new BookingNotFound(pnr);
                if (!offered.contains(offerId)) throw new OfferNotFound(offerId);
                Offer offer = d.offers.get(offerId);
                if (offer.seatsLeft() <= 0) throw new NoSeatsLeft(offerId);
                change = store(d, offer, offer.seatsLeft() - 1);
            }
            d.listeners.send(change);
        }
        return new Acceptance(ids.getAndIncrement(), disruption, pnr, offerId, clock.instant());
    }

    /**
     * Подписка на перемены мест по предложениям сбоя — в потоке того, кто их сделал, после сохранения. Сбоя нет —
     * {@link DisruptionNotFound}. Журнал: {@code follow offers <сбой>}.
     */
    public synchronized Subscription subscribe(long disruption, Consumer<Change> listener) {
        log.add("follow offers " + disruption);
        return disruption(disruption).listeners.add(listener);
    }

    /** Сколько подписок на сбой открыто сейчас. */
    public synchronized int subscribers(long disruption) {
        Disruption d = disruptions.get(disruption);
        return d == null ? 0 : d.listeners.size();
    }

    /** Для проверки: действие внутри следующего чтения — выборка сделана, ответ ещё не отдан. */
    public void duringNextRead(Runnable action) { hook.set(action); }

    private void update(long disruption, String offerId, int seats) {
        synchronized (publishing) {
            Change change;
            Disruption d;
            synchronized (this) {
                d = disruption(disruption);
                Offer offer = d.offers.get(offerId);
                if (offer == null) throw new OfferNotFound(offerId);
                change = store(d, offer, seats);
            }
            d.listeners.send(change);
        }
    }

    private static Change store(Disruption d, Offer offer, int seats) {
        Offer next = new Offer(offer.id(), offer.kind(), offer.flightId(), offer.flight(), offer.hotel(), seats,
                offer.holdUntil());
        d.offers.put(next.id(), next);
        return new Change(++d.revision, next);
    }

    private Disruption disruption(long disruption) {
        Disruption d = disruptions.get(disruption);
        if (d == null) throw new DisruptionNotFound(disruption);
        return d;
    }
}
