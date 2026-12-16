package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;

/**
 * Комитенты и договоры комиссии: партия вещей комитента и условия, на которых дом её продаёт. Адрес партии на сайте —
 * {@code /consignments/{id}}: номер партии — номер договора в ядре.
 *
 * <p>Опись партии ({@link #takeInventory}) — долгий вызов: на каждую вещь он стоит в задержке {@link Gate}.
 */
public final class Consignments {

    /** Досье комитента для специалиста. Паспорт и банковский счёт — служебные поля дома. */
    public record Consignor(long id, String name, String phone, String email, String passport, String bankAccount,
                            String city, LocalDate since) {}

    /** Ставки договора: комиссия и страховка — проценты, съёмка — плата за вещь. */
    public record Rates(BigDecimal commission, BigDecimal insurance, Money photoFee) {}

    /** Условия договора: ставки, резервы по вещам (номер вещи → резерв), съёмка (список ракурсов), примечания. */
    public record Terms(Rates rates, Map<Long, Money> reserves, List<String> photography, String notes) {}

    /** Договор: номер документа ({@code "К-2026/118"}), комитент, вещи партии, условия, версия (ведёт ядро). */
    public record Contract(long id, String number, long consignor, List<Long> items, Terms terms, long version) {}

    /** Итог описи: сколько вещей, строка на вещь, когда закончили. */
    public record Inventory(long contract, int items, List<String> lines, Instant finishedAt) {}

    private final Map<Long, Consignor> consignors = new ConcurrentHashMap<>();
    private final Map<Long, Contract> contracts = new ConcurrentHashMap<>();
    private final CallLog log;
    private final AuctionClock clock;
    private final Gate gate;

    public Consignments(CallLog log, AuctionClock clock, Gate gate) { this.log = log; this.clock = clock; this.gate = gate; }

    /** Для проверки: положить комитента. */
    public Consignments put(Consignor c) { consignors.put(c.id(), c); return this; }

    /** Для проверки: положить договор. */
    public Consignments put(Contract c) { contracts.put(c.id(), c); return this; }

    /** Досье комитента. Нет — {@link ConsignorNotFound}. */
    public Consignor consignor(long id) {
        log.add("consignor " + id);
        return findConsignor(id);
    }

    /** Договор по номеру. Нет — {@link ContractNotFound}. */
    public Contract contract(long id) {
        log.add("contract " + id);
        return find(id);
    }

    /** Договоры комитента по номеру. Нет комитента — {@link ConsignorNotFound}. */
    public List<Contract> contractsOf(long consignor) {
        log.add("contracts-of " + consignor);
        findConsignor(consignor);
        return contracts.values().stream().filter(c -> c.consignor() == consignor)
                .sorted(Comparator.comparingLong(Contract::id)).toList();
    }

    /**
     * Сохранить договор целиком — всеми полями, какие пришли; номер договора в ядре — {@code contract.id()}, версию
     * ставит ядро. Условия ядро не проверяет. Нет договора — {@link ContractNotFound}.
     */
    public synchronized Contract save(Contract contract) {
        log.add("contract-save " + contract.id());
        Contract before = find(contract.id());
        Contract next = new Contract(contract.id(), contract.number(), contract.consignor(), contract.items(),
                contract.terms(), before.version() + 1);
        contracts.put(next.id(), next);
        return next;
    }

    /**
     * Опись партии: вещь за вещью, на каждой — задержка {@link Gate} и {@code progress} с числом описанных вещей.
     * Долго; каждый вызов — новая опись. Нет договора — {@link ContractNotFound}.
     */
    public Inventory takeInventory(long contract, IntConsumer progress) {
        log.add("inventory " + contract);
        Contract c = find(contract);
        List<String> lines = new ArrayList<>();
        for (Long item : c.items()) {
            gate.pass();
            lines.add("вещь " + item + " — описана");
            progress.accept(lines.size());
        }
        return new Inventory(contract, lines.size(), List.copyOf(lines), clock.now());
    }

    // Для соседних служб ядра — без записи в журнал обращений.

    Consignor findConsignor(long id) {
        Consignor c = consignors.get(id);
        if (c == null) throw new ConsignorNotFound(id);
        return c;
    }

    private Contract find(long id) {
        Contract c = contracts.get(id);
        if (c == null) throw new ContractNotFound(id);
        return c;
    }
}
