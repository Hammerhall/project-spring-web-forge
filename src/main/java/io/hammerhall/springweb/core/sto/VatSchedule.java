package io.hammerhall.springweb.core.sto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;

/**
 * Ставки НДС во времени: с какого момента какая ставка. Ставка — доля ({@code 0.22}), а не проценты.
 * Ступени — по возрастанию {@code from}; первая действует и до своего {@code from}.
 */
public record VatSchedule(List<Step> steps) {

    /** С момента {@code from} — ставка {@code rate}. */
    public record Step(Instant from, BigDecimal rate) {}

    /** Начало 2026 года по Москве: с этого момента — 22 %. */
    public static final Instant NEW_YEAR_2026 = OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(3)).toInstant();

    public VatSchedule {
        steps = steps.stream().sorted(Comparator.comparing(Step::from)).toList();
        if (steps.isEmpty()) throw new IllegalArgumentException("нет ни одной ставки");
    }

    /** НДС в России: 20 % — до 01.01.2026 00:00 по Москве, 22 % — с этого момента. */
    public static VatSchedule russia() {
        return new VatSchedule(List.of(new Step(Instant.EPOCH, new BigDecimal("0.20")), new Step(NEW_YEAR_2026, new BigDecimal("0.22"))));
    }

    /** Ставка в момент {@code moment}. */
    public BigDecimal rateAt(Instant moment) {
        BigDecimal rate = steps.getFirst().rate();
        for (Step s : steps) if (!moment.isBefore(s.from())) rate = s.rate();
        return rate;
    }
}
