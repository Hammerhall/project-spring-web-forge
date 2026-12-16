package io.hammerhall.springweb.core.auc;

import java.time.Instant;
import java.time.ZoneId;

/**
 * Часы дома. В проверке — заданное время: {@link #fixed} стоят, {@link ManualClock} двигает проверка.
 * Пояс дома — {@link #zone()}: по нему считаются календарные дни, полночь и даты торгов.
 */
public interface AuctionClock {

    /** Пояс дома, если проверка не задала другой. */
    ZoneId HOUSE_ZONE = ZoneId.of("Europe/Moscow");

    Instant now();

    /** Пояс дома. */
    default ZoneId zone() { return HOUSE_ZONE; }

    /**
     * Такт часов: слушатель зовётся, когда проверка даёт такт ({@link ManualClock#tick()}). Стоящие часы не
     * тикают — подписка ничего не делает. Закрыть подписку — {@link Subscription#close()}.
     */
    default Subscription onTick(Runnable listener) { return Subscription.NONE; }

    static AuctionClock fixed(Instant at) { return () -> at; }

    static AuctionClock fixed(Instant at, ZoneId zone) {
        return new AuctionClock() {
            @Override public Instant now() { return at; }
            @Override public ZoneId zone() { return zone; }
        };
    }
}
