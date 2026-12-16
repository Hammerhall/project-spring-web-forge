package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Доплата за багаж сверх нормы: расчёт и оплата по тарифу направления брони — за килограмм.
 *
 * <p>Отказы — по порядку проверки: брони нет — {@link BookingNotFound}; вес меньше нуля — {@link NegativeWeight};
 * на направлении нет тарифа — {@link NoExcessTariff}. Вес не задан ({@code null}) — сбой
 * {@link IllegalArgumentException}.
 */
public final class ExcessBaggage {

    /** Расчёт: бронь, килограммы сверх нормы, валюта, сумма доплаты. */
    public record Quote(String pnr, BigDecimal kilos, String currency, BigDecimal fee) {}

    /** Оплаченная доплата: номер платежа, бронь, килограммы, валюта, сумма. */
    public record Payment(long id, String pnr, BigDecimal kilos, String currency, BigDecimal fee) {}

    private record Leg(String from, String to) {}

    private record Tariff(String currency, BigDecimal perKilo) {}

    private final Map<String, Leg> bookings = new ConcurrentHashMap<>();
    private final Map<Leg, Tariff> tariffs = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(30_001);
    private final CallLog log;

    public ExcessBaggage(CallLog log) { this.log = log; }

    /** Для проверки: бронь и её направление. */
    public ExcessBaggage booking(String pnr, String from, String to) { bookings.put(pnr, new Leg(from, to)); return this; }

    /** Для проверки: тариф направления за килограмм. */
    public ExcessBaggage tariff(String from, String to, String currency, BigDecimal perKilo) {
        tariffs.put(new Leg(from, to), new Tariff(currency, perKilo));
        return this;
    }

    /** Сколько стоит {@code kilos} сверх нормы. Журнал: {@code excess-quote <бронь> <кг>}. */
    public Quote quote(String pnr, BigDecimal kilos) {
        log.add("excess-quote " + pnr + " " + kilos);
        return quote0(pnr, kilos);
    }

    /** Оплатить {@code kilos} сверх нормы — каждый вызов списывает. Журнал: {@code excess-pay <бронь> <кг>}. */
    public Payment pay(String pnr, BigDecimal kilos) {
        log.add("excess-pay " + pnr + " " + kilos);
        Quote quote = quote0(pnr, kilos);
        return new Payment(ids.getAndIncrement(), pnr, kilos, quote.currency(), quote.fee());
    }

    private Quote quote0(String pnr, BigDecimal kilos) {
        Leg leg = Tables.find(bookings, pnr);
        if (leg == null) throw new BookingNotFound(pnr);
        if (kilos == null) throw new IllegalArgumentException("вес не задан");
        if (kilos.signum() < 0) throw new NegativeWeight(kilos);
        Tariff tariff = tariffs.get(leg);
        if (tariff == null) throw new NoExcessTariff(leg.from(), leg.to());
        return new Quote(pnr, kilos, tariff.currency(), tariff.perKilo().multiply(kilos).setScale(2, RoundingMode.HALF_UP));
    }
}
