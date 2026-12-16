package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Счета покупателям и их оплата. Каждый вызов {@link #pay}, {@link #payInFull} и {@link #transfer} — настоящее
 * списание, каждый {@link #issue} — новый счёт: ядро повторов не узнаёт. Долгие вызовы ({@code pay},
 * {@code payInFull}, {@code issue}) стоят в задержке {@link Gate}, пока её не отпустит проверка.
 */
public final class InvoiceLedger {

    public record Payment(long id, long invoice, Money amount, String method, Instant at) {}

    public enum Status { OPEN, PAID, CANCELLED }

    /** Счёт покупателю. {@code paid} — сколько уже оплачено; {@code due} — срок оплаты, после него растут пени. */
    public record Invoice(long id, String sale, long client, List<Integer> lots, Money amount, Money paid,
                          Status status, LocalDate due, long version) {

        /** Новый неоплаченный счёт, версия 1. */
        public static Invoice open(long id, String sale, long client, List<Integer> lots, Money amount, LocalDate due) {
            return new Invoice(id, sale, client, List.copyOf(lots), amount, new Money(0), Status.OPEN, due, 1);
        }

        /** Сколько осталось оплатить (не меньше нуля). */
        public Money outstanding() { return paid.isLessThan(amount) ? amount.minus(paid) : new Money(0); }
    }

    /** Плательщик банковского перевода. */
    public record Payer(String name, String bank, String account, String country) {}

    /** Строка разноски перевода: какой счёт сколько получает. */
    public record Allocation(long invoice, Money amount) {}

    public record BankTransfer(long id, long client, Payer payer, Money amount, List<Allocation> allocations, Instant at) {}

    /** Номера последних изменений счетов и платежей клиента. Дёшево. */
    public record Versions(long invoices, long payments) {}

    /** Строка выписки: счёт, дней просрочки на сегодня, пени, сколько платить сейчас. */
    public record StatementLine(Invoice invoice, long overdueDays, Money penalty, Money toPay) {}

    /** Выписка клиента на день {@code day} (по часам и поясу дома). */
    public record Statement(long client, LocalDate day, List<StatementLine> lines, Money total) {}

    /** Задержка списания: проверка решает, когда оно закончится. */
    public interface Gate extends io.hammerhall.springweb.core.auc.Gate {}

    private final CallLog log;
    private final AuctionClock clock;
    private final Gate gate;
    private final AtomicLong ids = new AtomicLong(70_001);
    private final AtomicLong invoiceIds = new AtomicLong(30_001);
    private final AtomicLong transferIds = new AtomicLong(90_001);
    private final Map<Long, Invoice> invoices = new ConcurrentHashMap<>();
    private final Map<Long, List<Payment>> payments = new ConcurrentHashMap<>();
    private final Map<Long, AtomicLong> invoiceVersions = new ConcurrentHashMap<>();
    private final Map<Long, AtomicLong> paymentVersions = new ConcurrentHashMap<>();
    private final List<BankTransfer> transfers = new CopyOnWriteArrayList<>();
    private volatile BigDecimal penaltyPerDay = new BigDecimal("0.001");

    public InvoiceLedger(CallLog log, AuctionClock clock, Gate gate) {
        this.log = log; this.clock = clock; this.gate = gate;
    }

    /** Для проверки: положить счёт. */
    public synchronized InvoiceLedger put(Invoice invoice) {
        invoices.put(invoice.id(), invoice);
        bump(invoiceVersions, invoice.client());
        return this;
    }

    /** Для проверки: пени за день просрочки — доля от неоплаченного (по умолчанию 0.001, то есть 0,1 %). */
    public InvoiceLedger penaltyRate(BigDecimal perDay) { this.penaltyPerDay = perDay; return this; }

    /** Для проверки: все банковские переводы, как их записало ядро. */
    public List<BankTransfer> transfers() { return List.copyOf(transfers); }

    /** Списание по счёту. Счёт ядро не проверяет: известный счёт получает оплату, неизвестный — нет. */
    public Payment pay(long invoice, Money amount, String method) {
        log.add("pay " + invoice + " " + amount + " " + method);
        gate.pass();
        Payment payment = new Payment(ids.getAndIncrement(), invoice, amount, method, clock.now());
        apply(payment);
        return payment;
    }

    /** Оплатить остаток счёта целиком. */
    public Payment payInFull(long invoice, String method) {
        log.add("pay-in-full " + invoice + " " + method);
        Invoice current = payable(invoice);
        gate.pass();
        Payment payment = new Payment(ids.getAndIncrement(), invoice, current.outstanding(), method, clock.now());
        apply(payment);
        return payment;
    }

    public Invoice invoice(long id) {
        log.add("invoice " + id);
        return find(id);
    }

    /** Счета клиента по номеру. */
    public List<Invoice> ofClient(long client) {
        log.add("invoices " + client);
        return invoices.values().stream().filter(i -> i.client() == client)
                .sorted(Comparator.comparingLong(Invoice::id)).toList();
    }

    /** Платежи по счёту в порядке поступления. */
    public List<Payment> payments(long invoice) {
        log.add("payments " + invoice);
        return List.copyOf(payments.getOrDefault(invoice, List.of()));
    }

    /** Выставить новый счёт. Каждый вызов — новый счёт с новым номером. */
    public Invoice issue(String sale, long client, List<Integer> lots, Money amount, LocalDate due) {
        log.add("issue " + sale + " " + client);
        gate.pass();
        synchronized (this) {
            long id = invoiceIds.getAndIncrement();
            while (invoices.containsKey(id)) id = invoiceIds.getAndIncrement();
            Invoice invoice = Invoice.open(id, sale, client, lots, amount, due);
            invoices.put(id, invoice);
            bump(invoiceVersions, client);
            return invoice;
        }
    }

    /** Аннулировать счёт. */
    public synchronized Invoice annul(long id) {
        log.add("annul " + id);
        Invoice current = payable(id);
        Invoice next = new Invoice(id, current.sale(), current.client(), current.lots(), current.amount(), current.paid(),
                Status.CANCELLED, current.due(), current.version() + 1);
        invoices.put(id, next);
        bump(invoiceVersions, current.client());
        return next;
    }

    /**
     * Банковский перевод клиента, разнесённый по счетам. Ядро записывает перевод как есть: суммы, повторы счетов
     * и чужие счета не проверяет; известные счета получают свою часть.
     */
    public BankTransfer transfer(long client, Payer payer, Money amount, List<Allocation> allocations) {
        log.add("bank-transfer " + client + " " + amount);
        BankTransfer transfer = new BankTransfer(transferIds.getAndIncrement(), client, payer, amount,
                List.copyOf(allocations), clock.now());
        transfers.add(transfer);
        for (Allocation a : allocations) {
            apply(new Payment(ids.getAndIncrement(), a.invoice(), a.amount(), "transfer-" + transfer.id(), transfer.at()));
        }
        bump(paymentVersions, client);
        return transfer;
    }

    /** Номера последних изменений счетов и платежей клиента. Дёшево. */
    public Versions versions(long client) {
        log.add("ledger-versions " + client);
        return new Versions(version(invoiceVersions, client), version(paymentVersions, client));
    }

    /**
     * Выписка клиента на сегодня: открытые счета с пенями за каждый день просрочки (сегодня — по часам и поясу
     * дома). Дорого: собирает счета и платежи заново.
     */
    public Statement statement(long client) {
        log.add("statement " + client);
        LocalDate day = LocalDate.ofInstant(clock.now(), clock.zone());
        List<StatementLine> lines = new ArrayList<>();
        Money total = new Money(0);
        for (Invoice i : invoices.values().stream().filter(i -> i.client() == client)
                .sorted(Comparator.comparingLong(Invoice::id)).toList()) {
            if (i.status() != Status.OPEN) {
                lines.add(new StatementLine(i, 0, new Money(0), new Money(0)));
                continue;
            }
            long overdue = Math.max(0, ChronoUnit.DAYS.between(i.due(), day));
            Money penalty = new Money(BigDecimal.valueOf(i.outstanding().kopecks()).multiply(penaltyPerDay)
                    .multiply(BigDecimal.valueOf(overdue)).setScale(0, RoundingMode.HALF_UP).longValueExact());
            Money toPay = i.outstanding().plus(penalty);
            lines.add(new StatementLine(i, overdue, penalty, toPay));
            total = total.plus(toPay);
        }
        return new Statement(client, day, List.copyOf(lines), total);
    }

    private Invoice find(long id) {
        Invoice i = invoices.get(id);
        if (i == null) throw new InvoiceNotFound(id);
        return i;
    }

    /** Счёт, который ещё можно оплатить или аннулировать. */
    private Invoice payable(long id) {
        Invoice i = find(id);
        if (i.status() == Status.CANCELLED) throw new InvoiceCancelled(id);
        if (i.status() == Status.PAID) throw new InvoicePaid(id);
        return i;
    }

    private synchronized void apply(Payment payment) {
        payments.computeIfAbsent(payment.invoice(), k -> new CopyOnWriteArrayList<>()).add(payment);
        Invoice i = invoices.get(payment.invoice());
        if (i == null) return;
        Money paid = i.paid().plus(payment.amount());
        Status status = i.status() == Status.OPEN && !paid.isLessThan(i.amount()) ? Status.PAID : i.status();
        invoices.put(i.id(), new Invoice(i.id(), i.sale(), i.client(), i.lots(), i.amount(), paid, status, i.due(),
                i.version() + 1));
        bump(invoiceVersions, i.client());
        bump(paymentVersions, i.client());
    }

    private static void bump(Map<Long, AtomicLong> versions, long client) {
        versions.computeIfAbsent(client, c -> new AtomicLong()).incrementAndGet();
    }

    private static long version(Map<Long, AtomicLong> versions, long client) {
        AtomicLong v = versions.get(client);
        return v == null ? 0 : v.get();
    }
}
