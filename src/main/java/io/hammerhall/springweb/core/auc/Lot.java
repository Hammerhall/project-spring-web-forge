package io.hammerhall.springweb.core.auc;

import java.time.Instant;

/**
 * Лот в учёте дома ({@link Lots}) — полная запись, со служебными полями: резерв, комитент, вещь, специалист.
 * Для показа покупателю она не годится как есть. Номер лота — сквозной по дому.
 *
 * <p>{@code maker}, {@code item}, {@code consignor}, {@code specialist}, эстимейт, резерв и {@code current} могут
 * быть {@code null} — «не задано». {@code current} — текущая цена, у проданного — цена молотка; ставок не было —
 * {@code null}. {@code version} растёт на каждое изменение лота, {@code changedAt} — время последнего изменения.
 *
 * <p>Для проверки: {@code Lot.of(…)} и {@code with…} — собрать запись по частям.
 */
public record Lot(int number, String sale, String title, String department, Long maker, Long item, Long consignor,
                  Long specialist, Money start, Money estimateLow, Money estimateHigh, Money reserve, Money current,
                  LotState state, long version, Instant changedAt) {

    /** Опубликованный лот без эстимейта, резерва и ставок; версия 1. */
    public static Lot of(int number, String sale, String title, String department, Money start) {
        return new Lot(number, sale, title, department, null, null, null, null, start, null, null, null, null,
                LotState.PUBLISHED, 1, Instant.EPOCH);
    }

    public Lot withSale(String v) { return new Lot(number, v, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withTitle(String v) { return new Lot(number, sale, v, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withDepartment(String v) { return new Lot(number, sale, title, v, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withMaker(Long v) { return new Lot(number, sale, title, department, v, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withItem(Long v) { return new Lot(number, sale, title, department, maker, v, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withConsignor(Long v) { return new Lot(number, sale, title, department, maker, item, v, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withSpecialist(Long v) { return new Lot(number, sale, title, department, maker, item, consignor, v, start, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withStart(Money v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, v, estimateLow, estimateHigh, reserve, current, state, version, changedAt); }
    public Lot withEstimate(Money low, Money high) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, low, high, reserve, current, state, version, changedAt); }
    public Lot withReserve(Money v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, v, current, state, version, changedAt); }
    public Lot withCurrent(Money v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, v, state, version, changedAt); }
    public Lot withState(LotState v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, v, version, changedAt); }
    public Lot withVersion(long v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, v, changedAt); }
    public Lot withChangedAt(Instant v) { return new Lot(number, sale, title, department, maker, item, consignor, specialist, start, estimateLow, estimateHigh, reserve, current, state, version, v); }
}
