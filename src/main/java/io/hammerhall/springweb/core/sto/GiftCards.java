package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Подарочные карты магазина. */
public final class GiftCards {

    /** Подарочная карта: номер, оформление, город, номинал, получатель, поздравление, когда выпущена. */
    public record GiftCard(String number, String design, String city, BigDecimal nominal, String recipient,
                           String greeting, Instant issuedAt) {}

    private final Set<String> designs = ConcurrentHashMap.newKeySet();
    private final AtomicLong numbers = new AtomicLong(1_000_001);
    private final CallLog log;
    private final Clock clock;

    public GiftCards(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: какие оформления есть ({@code birthday}, {@code new-year}). */
    public GiftCards designs(String... names) { designs.addAll(Set.of(names)); return this; }

    /**
     * Выпустить карту ({@code GC-1000001}). Нет оформления — {@link NotFound} {@code GIFT_DESIGN}. Номинал, получателя
     * и текст ядро не проверяет. Журнал: {@code gift birthday Казань 3000}.
     */
    public GiftCard issue(String design, String city, BigDecimal nominal, String recipient, String greeting) {
        log.add("gift " + design + " " + city + " " + nominal);
        if (design == null || !designs.contains(design)) throw new NotFound(NotFound.Kind.GIFT_DESIGN, design);
        return new GiftCard("GC-" + numbers.getAndIncrement(), design, city, nominal, recipient, greeting, clock.instant());
    }
}
