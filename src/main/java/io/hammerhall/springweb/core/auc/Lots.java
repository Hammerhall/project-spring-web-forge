package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Учёт лотов дома: полные записи {@link Lot}, их состояние и версия. Списки — в порядке номеров лотов.
 * Изменения ядро делает как сказано, правил дома не проверяет: снимет лот в любом состоянии, переведёт в любой
 * отдел. Каждое изменение — новая версия лота и время изменения по часам дома.
 */
public final class Lots {

    /** Карточка лота на языке дома ({@code ru}, {@code en}, {@code de}…): название и описание. */
    public record LotText(int number, String language, String title, String description) {}

    /** Сводка сезона отдела: продано, не продано, выручка — сумма цен молотка проданных. */
    public record Season(String department, int sold, int unsold, Money revenue) {}

    /** Ссылка на литературу в черновике лота. */
    public record Reference(String author, String title, Integer year, String pages) {}

    /** Черновик лота от каталогизатора отдела. */
    public record Draft(long id, String department, String title, String maker, String dating, String dimensions,
                        Money estimateLow, Money estimateHigh, List<Reference> literature, Instant at) {}

    /** Покупка непроданного лота после торгов: по резерву (нет резерва — по стартовой цене). */
    public record AfterSalePurchase(long id, int lot, long client, Money price, Instant at) {}

    private final Map<Integer, Lot> lots = new ConcurrentHashMap<>();
    private final Map<String, LotText> texts = new ConcurrentHashMap<>();
    private final List<Integer> highlights = new CopyOnWriteArrayList<>();
    private final List<Draft> drafts = new CopyOnWriteArrayList<>();
    private final AtomicLong draftIds = new AtomicLong(1);
    private final AtomicLong purchaseIds = new AtomicLong(60_001);
    private final CallLog log;
    private final AuctionClock clock;

    public Lots(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить лот как есть. */
    public Lots put(Lot lot) { lots.put(lot.number(), lot); return this; }

    /** Для проверки: карточка лота на языке. */
    public Lots putText(LotText text) { texts.put(text.number() + "/" + text.language(), text); return this; }

    /** Для проверки: подборка специалистов — номера лотов по порядку (заменяет прежнюю). */
    public synchronized Lots highlight(Integer... numbers) {
        highlights.clear();
        highlights.addAll(List.of(numbers));
        return this;
    }

    /** Для проверки: черновики, как их записало ядро. */
    public List<Draft> drafts() { return List.copyOf(drafts); }

    public Lot lot(int number) {
        log.add("lot " + number);
        return find(number);
    }

    /** Версия лота. Дёшево: карточку не читает. */
    public long version(int number) {
        log.add("lot-version " + number);
        return find(number).version();
    }

    /** Лоты по номерам — одним обращением; номеров, которых нет, в ответе нет. */
    public List<Lot> byNumbers(Collection<Integer> numbers) {
        log.add("lots " + join(numbers));
        Set<Integer> wanted = Set.copyOf(numbers);
        return select(l -> wanted.contains(l.number()));
    }

    /** Все лоты торгов. */
    public List<Lot> ofSale(String sale) {
        log.add("lots-of-sale " + sale);
        return select(l -> Objects.equals(l.sale(), sale));
    }

    /**
     * Лоты торгов, чей эстимейт попадает в вилку: нижняя граница эстимейта не ниже {@code from}, верхняя — не выше
     * {@code to}; {@code null} — этот конец открыт. Лот без эстимейта попадает только в вилку, открытую с обеих
     * сторон. Перевёрнутую вилку ядро не исправляет: в неё не попадает ничего.
     */
    public List<Lot> inEstimate(String sale, Money from, Money to) {
        log.add("lots-in-estimate " + sale + " " + from + " " + to);
        return select(l -> Objects.equals(l.sale(), sale) && fits(l, from, to));
    }

    public List<Lot> byMaker(long maker) {
        log.add("lots-of-maker " + maker);
        return select(l -> l.maker() != null && l.maker() == maker);
    }

    /** Лоты всех мастеров набора — одним обращением. Пустой набор — пустой список. */
    public List<Lot> byMakers(Collection<Long> makers) {
        log.add("lots-of-makers " + join(makers));
        Set<Long> wanted = Set.copyOf(makers);
        return select(l -> l.maker() != null && wanted.contains(l.maker()));
    }

    public List<Lot> byItem(long item) {
        log.add("lots-of-item " + item);
        return select(l -> l.item() != null && l.item() == item);
    }

    /** Лоты всех вещей набора — одним обращением. */
    public List<Lot> byItems(Collection<Long> items) {
        log.add("lots-of-items " + join(items));
        Set<Long> wanted = Set.copyOf(items);
        return select(l -> l.item() != null && wanted.contains(l.item()));
    }

    /** Подборка специалистов: номера лотов в порядке подборки. */
    public List<Integer> highlights() {
        log.add("highlights");
        return List.copyOf(highlights);
    }

    /** Карточка лота на языке. Нет лота — {@link LotNotFound}; нет карточки на этом языке — {@link UnknownLanguage}. */
    public LotText text(int number, String language) {
        log.add("lot-text " + number + " " + language);
        find(number);
        LotText text = texts.get(number + "/" + language);
        if (text == null) throw new UnknownLanguage(language);
        return text;
    }

    /** Сводка сезона отдела по всем его лотам. Дорого: ядро пересчитывает её на каждый вызов. */
    public Season season(String department) {
        log.add("season " + department);
        List<Lot> own = select(l -> Objects.equals(l.department(), department));
        List<Lot> sold = own.stream().filter(l -> l.state() == LotState.SOLD).toList();
        int unsold = (int) own.stream().filter(l -> l.state() == LotState.UNSOLD).count();
        Money revenue = sold.stream().map(Lot::current).filter(Objects::nonNull).reduce(new Money(0), Money::plus);
        return new Season(department, sold.size(), unsold, revenue);
    }

    /** Снять лот — в любом состоянии. */
    public Lot withdraw(int number) {
        log.add("withdraw " + number);
        return change(number, l -> l.withState(LotState.WITHDRAWN));
    }

    /** Перевести лот в другой отдел. Возвращает лот после перевода. */
    public Lot transfer(int number, String department) {
        log.add("transfer " + number + " " + department);
        return change(number, l -> l.withDepartment(department));
    }

    /** Новый эстимейт лота. Снятому — {@link LotWithdrawn}; нижняя граница выше верхней — {@link EstimateReversed}. */
    public Lot estimate(int number, Money low, Money high) {
        log.add("estimate " + number + " " + low + " " + high);
        Lot lot = find(number);
        if (lot.state() == LotState.WITHDRAWN) throw new LotWithdrawn(number);
        if (high.isLessThan(low)) throw new EstimateReversed(number, low, high);
        return change(number, l -> l.withEstimate(low, high));
    }

    /**
     * Купить непроданный лот после торгов — по резерву, а без резерва — по стартовой цене. Лот становится проданным.
     * Не в состоянии «не продан» — {@link LotNotAvailable}.
     */
    public synchronized AfterSalePurchase buyAfterSale(int number, long client) {
        log.add("after-sale " + number + " " + client);
        Lot lot = find(number);
        if (lot.state() != LotState.UNSOLD) throw new LotNotAvailable(number, lot.state());
        Money price = lot.reserve() != null ? lot.reserve() : lot.start();
        Lot sold = change(number, l -> l.withState(LotState.SOLD).withCurrent(price));
        return new AfterSalePurchase(purchaseIds.getAndIncrement(), number, client, price, sold.changedAt());
    }

    /** Черновик лота от каталогизатора: ядро записывает его как есть, каждый вызов — новый черновик. */
    public Draft draft(String department, String title, String maker, String dating, String dimensions,
                       Money estimateLow, Money estimateHigh, List<Reference> literature) {
        log.add("draft " + department);
        Draft draft = new Draft(draftIds.getAndIncrement(), department, title, maker, dating, dimensions, estimateLow,
                estimateHigh, literature == null ? List.of() : List.copyOf(literature), clock.now());
        drafts.add(draft);
        return draft;
    }

    // Для соседних служб ядра — без записи в журнал обращений.

    Lot find(int number) {
        Lot lot = lots.get(number);
        if (lot == null) throw new LotNotFound(number);
        return lot;
    }

    /** Изменить лот: новая версия и время изменения. */
    synchronized Lot change(int number, UnaryOperator<Lot> how) {
        Lot before = find(number);
        Lot after = how.apply(before).withVersion(before.version() + 1).withChangedAt(clock.now());
        lots.put(number, after);
        return after;
    }

    private List<Lot> select(Predicate<Lot> which) {
        return lots.values().stream().filter(which).sorted(Comparator.comparingInt(Lot::number)).toList();
    }

    private static boolean fits(Lot l, Money from, Money to) {
        if (from == null && to == null) return true;
        if (l.estimateLow() == null || l.estimateHigh() == null) return false;
        return (from == null || !l.estimateLow().isLessThan(from)) && (to == null || !to.isLessThan(l.estimateHigh()));
    }

    /** Ключи для журнала обращений: по возрастанию (числа — как числа), через запятую. */
    static String join(Collection<?> keys) {
        return keys.stream().map(k -> (Object) k).sorted((a, b) -> a instanceof Number x && b instanceof Number y
                        ? Long.compare(x.longValue(), y.longValue()) : String.valueOf(a).compareTo(String.valueOf(b)))
                .map(String::valueOf).collect(Collectors.joining(","));
    }
}
