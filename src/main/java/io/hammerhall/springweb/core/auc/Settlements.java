package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Расчёты с комитентами после торгов и выплаты по ним. Выплата ({@link #payOut}) — долгий перевод: вызов стоит
 * в задержке {@link Gate}, пока её не отпустит проверка; каждый вызов — настоящий перевод.
 *
 * <p>Выплата возможна после оплаты покупателем ({@code buyerPaidAt}) и срока ожидания ({@link #holdPeriod()}) — это
 * данные; ядро само их не проверяет.
 */
public final class Settlements {

    /** Строка расчёта — вещь: лот, цена молотка, комиссия дома. */
    public record Line(long item, int lot, Money hammer, Money commission) {}

    /** Удержание: вид ({@code insurance}, {@code photo}, {@code storage}…) и сумма. */
    public record Deduction(String kind, Money amount) {}

    public enum Status { DRAFT, APPROVED, PAID_OUT }

    /**
     * Расчёт с комитентом по торгам: продано (сумма молотка), комиссия, удержания, к выплате. {@code buyerPaidAt} —
     * когда покупатели оплатили ({@code null} — ещё нет). {@code version} растёт на каждое изменение.
     */
    public record Settlement(long id, long consignor, String sale, List<Line> lines, List<Deduction> deductions,
                             Money sold, Money commission, Money withheld, Money payable, Status status,
                             Instant buyerPaidAt, long version) {

        /** Черновик расчёта: итоги ядро считает по строкам и удержаниям; версия 1. */
        public static Settlement of(long id, long consignor, String sale, List<Line> lines, List<Deduction> deductions,
                                    Instant buyerPaidAt) {
            return total(id, consignor, sale, lines, deductions, Status.DRAFT, buyerPaidAt, 1);
        }

        static Settlement total(long id, long consignor, String sale, List<Line> lines, List<Deduction> deductions,
                                Status status, Instant buyerPaidAt, long version) {
            Money sold = lines.stream().map(Line::hammer).reduce(new Money(0), Money::plus);
            Money commission = lines.stream().map(Line::commission).reduce(new Money(0), Money::plus);
            Money withheld = deductions.stream().map(Deduction::amount).reduce(new Money(0), Money::plus);
            return new Settlement(id, consignor, sale, List.copyOf(lines), List.copyOf(deductions), sold, commission,
                    withheld, sold.minus(commission).minus(withheld), status, buyerPaidAt, version);
        }
    }

    public enum PayoutStatus { IN_PROGRESS, DONE }

    /** Выплата: по какому расчёту и какой его версии, сумма, ход. */
    public record Payout(long id, long settlement, long consignor, Money amount, long settlementVersion,
                         PayoutStatus status, Instant startedAt, Instant finishedAt) {}

    private final Map<Long, Settlement> settlements = new ConcurrentHashMap<>();
    private final Map<Long, Payout> payouts = new ConcurrentHashMap<>();
    private final AtomicLong payoutIds = new AtomicLong(80_001);
    private volatile Duration hold = Duration.ofDays(14);
    private final CallLog log;
    private final AuctionClock clock;
    private final Sales sales;
    private final Consignments consignments;
    private final Gate gate;

    public Settlements(CallLog log, AuctionClock clock, Sales sales, Consignments consignments, Gate gate) {
        this.log = log; this.clock = clock; this.sales = sales; this.consignments = consignments; this.gate = gate;
    }

    /** Для проверки: положить расчёт. */
    public Settlements put(Settlement s) { settlements.put(s.id(), s); return this; }

    /** Для проверки: срок ожидания после оплаты покупателем (по умолчанию 14 дней). */
    public Settlements holdPeriod(Duration d) { this.hold = d; return this; }

    /** Для проверки: все выплаты, как их сделало ядро. */
    public List<Payout> allPayouts() {
        return payouts.values().stream().sorted(Comparator.comparingLong(Payout::id)).toList();
    }

    /**
     * Расчёт с комитентом по торгам. Отказы — по порядку проверки: нет комитента ({@link ConsignorNotFound}), нет
     * торгов ({@link SaleNotFound}), торги по часам ещё не закончились ({@link SettlementNotReady}), вещей комитента
     * на торгах не было ({@link SettlementNotFound}).
     */
    public Settlement settlement(long consignor, String sale) {
        log.add("settlement " + consignor + " " + sale);
        consignments.findConsignor(consignor);
        Sale s = sales.find(sale);
        if (clock.now().isBefore(s.closesAt())) throw new SettlementNotReady(consignor, sale, s.closesAt());
        return settlements.values().stream().filter(x -> x.consignor() == consignor && Objects.equals(x.sale(), sale))
                .findFirst().orElseThrow(() -> new SettlementNotFound(consignor, sale));
    }

    /** Расчёт по номеру. Нет — {@link SettlementNotFound}. */
    public Settlement settlement(long id) {
        log.add("settlement-id " + id);
        return find(id);
    }

    /** Расчёты комитента по номеру. Нет комитента — {@link ConsignorNotFound}. */
    public List<Settlement> ofConsignor(long consignor) {
        log.add("settlements-of " + consignor);
        consignments.findConsignor(consignor);
        return settlements.values().stream().filter(s -> s.consignor() == consignor)
                .sorted(Comparator.comparingLong(Settlement::id)).toList();
    }

    /** Строка расчёта по вещи. Вещь ни в одном расчёте — {@link ItemNotSettled}. */
    public Line forItem(long item) {
        log.add("settlement-item " + item);
        return settlements.values().stream().flatMap(s -> s.lines().stream()).filter(l -> l.item() == item).findFirst()
                .orElseThrow(() -> new ItemNotSettled(item));
    }

    /** Утвердить черновик. Нет — {@link SettlementNotFound}; не черновик — {@link SettlementLocked}. */
    public synchronized Settlement approve(long id) {
        log.add("approve " + id);
        Settlement s = find(id);
        if (s.status() != Status.DRAFT) throw new SettlementLocked(id, s.status());
        return store(Settlement.total(id, s.consignor(), s.sale(), s.lines(), s.deductions(), Status.APPROVED,
                s.buyerPaidAt(), s.version() + 1));
    }

    /** Бухгалтер поправил удержания: итоги пересчитаны, версия выросла. Выплаченный — {@link SettlementLocked}. */
    public synchronized Settlement correct(long id, List<Deduction> deductions) {
        log.add("correct " + id);
        Settlement s = find(id);
        if (s.status() == Status.PAID_OUT) throw new SettlementLocked(id, s.status());
        return store(Settlement.total(id, s.consignor(), s.sale(), s.lines(), deductions, s.status(), s.buyerPaidAt(),
                s.version() + 1));
    }

    /** Срок ожидания после оплаты покупателем, до которого выплачивать нельзя. */
    public Duration holdPeriod() {
        log.add("hold-period");
        return hold;
    }

    /**
     * Выплатить комитенту по расчёту — долгий перевод: пока стоит задержка, выплата «в работе». Каждый вызов —
     * новый перевод. Уже выплаченный расчёт — {@link SettlementLocked}.
     */
    public Payout payOut(long id) {
        log.add("payout " + id);
        Payout started;
        synchronized (this) {
            Settlement s = find(id);
            if (s.status() == Status.PAID_OUT) throw new SettlementLocked(id, s.status());
            started = new Payout(payoutIds.getAndIncrement(), id, s.consignor(), s.payable(), s.version(),
                    PayoutStatus.IN_PROGRESS, clock.now(), null);
            payouts.put(started.id(), started);
        }
        gate.pass();
        synchronized (this) {
            Payout done = new Payout(started.id(), id, started.consignor(), started.amount(), started.settlementVersion(),
                    PayoutStatus.DONE, started.startedAt(), clock.now());
            payouts.put(done.id(), done);
            Settlement s = find(id);
            store(Settlement.total(id, s.consignor(), s.sale(), s.lines(), s.deductions(), Status.PAID_OUT,
                    s.buyerPaidAt(), s.version() + 1));
            return done;
        }
    }

    /** Выплаты комитента по номеру, в том числе идущие. */
    public List<Payout> payouts(long consignor) {
        log.add("payouts " + consignor);
        return payouts.values().stream().filter(p -> p.consignor() == consignor)
                .sorted(Comparator.comparingLong(Payout::id)).toList();
    }

    private Settlement find(long id) {
        Settlement s = settlements.get(id);
        if (s == null) throw new SettlementNotFound(id);
        return s;
    }

    private Settlement store(Settlement s) { settlements.put(s.id(), s); return s; }
}
