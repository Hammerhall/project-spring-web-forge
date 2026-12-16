package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Заявки службы поддержки. Хранилище у заявок общее с сообщениями ({@link Messages}), журналом событий
 * ({@link TicketJournal}) и исходящими ({@link Outbox}); все четыре создаёт {@link TicketDesk}.
 *
 * <p>Ядро хранит и меняет заявки как велели. Отказывает только там, где действия нет вовсе: заявки не было
 * ({@link TicketNotFound}), она стёрта ({@link TicketErased}), слита в другую ({@link TicketMerged} — при изменении),
 * закрыта ({@link TicketClosed} — при сообщении, макросе, слиянии в неё).
 *
 * <p>Каждое изменение заявки поднимает её {@code version} на единицу, ставит {@code updatedAt} по часам ядра и пишет
 * событие в журнал.
 */
public final class Tickets {

    /** Смена статуса: когда, с какого ({@code null} — заявка заведена), на какой, кто сменил. */
    public record StatusChange(Instant at, TicketStatus from, TicketStatus to, String actor) {}

    /** Карточка заявки для правки целиком: приоритет, исполнитель ({@code null} — никто), теги. */
    public record TicketCard(Priority priority, Long assignee, List<String> tags) {
        public TicketCard { tags = tags == null ? List.of() : List.copyOf(tags); }
    }

    /** Свойства заявки для правки целиком: приоритет, теги, наблюдатели, поля бренда. */
    public record TicketProperties(Priority priority, List<String> tags, List<String> watchers, Map<String, String> fields) {
        public TicketProperties {
            tags = tags == null ? List.of() : List.copyOf(tags);
            watchers = watchers == null ? List.of() : List.copyOf(watchers);
            fields = fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
        }
    }

    /** Отбор заявок: пустое поле — любое значение. */
    public record TicketQuery(String brand, String queue, TicketStatus status, String tag) {
        public static TicketQuery inQueue(String queue) { return new TicketQuery(null, queue, null, null); }
    }

    /**
     * Порядок выдачи заявок очереди: поле и направление. Поля: {@code number}, {@code priority} (по возрастанию —
     * от {@code LOW} к {@code URGENT}), {@code status} (в порядке {@link TicketStatus}), {@code createdAt},
     * {@code updatedAt}.
     */
    public record Order(String field, boolean descending) {
        public static Order asc(String field) { return new Order(field, false); }
        public static Order desc(String field) { return new Order(field, true); }
    }

    /**
     * Ящик оператора: сколько его заявок в каждом статусе (все статусы, нули тоже) и первые нерешённые заявки — сначала
     * срочные, при равном приоритете — старые.
     */
    public record Inbox(long operator, Map<TicketStatus, Integer> counts, List<Ticket> first) {}

    /** Правило срока первого ответа для новой заявки — его даёт проверка; ядро само сроков не считает. */
    @FunctionalInterface
    public interface DueRule {
        Instant firstResponseDue(TicketDraft draft, Instant openedAt);

        /** Без срока: {@code firstResponseDue == null}. */
        static DueRule none() { return (draft, openedAt) -> null; }
    }

    private static final Set<TicketStatus> UNSOLVED =
            Set.of(TicketStatus.NEW, TicketStatus.OPEN, TicketStatus.PENDING, TicketStatus.ON_HOLD);

    private final CallLog log;
    private final TicketStore store;

    /** Создаёт {@link TicketDesk}. */
    Tickets(CallLog log, TicketStore store) { this.log = log; this.store = store; }

    TicketStore store() { return store; }

    // ================================================================ для проверки

    /** Для проверки: положить заявку как есть (история статусов — одна запись на момент создания, событий нет). */
    public Tickets put(Ticket ticket) { store.put(ticket); return this; }

    /** Для проверки: заявка с этим номером была и стёрта целиком. */
    public Tickets putErased(long number) { store.putErased(number); return this; }

    /** Для проверки: с какого номера заводить новые заявки (занятые номера пропускаются). */
    public Tickets numbersFrom(long next) { store.numbersFrom(next); return this; }

    /** Для проверки: правило срока первого ответа (по умолчанию — без срока). */
    public Tickets dueRule(DueRule rule) { store.dueRule(rule); return this; }

    /** Для проверки: задержка стирания личных данных одной заявки ({@link #scrub}). */
    public Tickets scrubGate(Gate gate) { store.scrubGate(gate); return this; }

    // ================================================================ чтение

    /** Заявка по номеру. Не было — {@link TicketNotFound}, стёрта — {@link TicketErased}; слитая — как есть, с {@code mergedInto}. */
    public Ticket ticket(long number) {
        log.add("ticket " + number);
        return store.ticket(number);
    }

    /** Версия заявки — дёшево, без чтения заявки. Отказы — как у {@link #ticket}. */
    public long version(long number) {
        log.add("version " + number);
        return store.ticket(number).version();
    }

    /** История статусов заявки по времени. */
    public List<StatusChange> history(long number) {
        log.add("history " + number);
        return store.history(number);
    }

    /** Свойства заявки: приоритет, теги, наблюдатели, поля бренда. */
    public TicketProperties properties(long number) {
        log.add("properties " + number);
        Ticket t = store.ticket(number);
        return new TicketProperties(t.priority(), t.tags(), t.watchers(), t.fields());
    }

    /**
     * Заявки очереди «как в базе»: по порядку {@code order} (при равенстве — по номеру), пропустив {@code offset},
     * не больше {@code limit}. Слитые дубли не входят. Незнакомое поле порядка — {@link UnknownSortField}.
     */
    public List<Ticket> inQueue(String queue, List<Order> order, int offset, int limit) {
        log.add("queue-tickets " + queue + " " + order.stream()
                .map(o -> o.field() + (o.descending() ? ":desc" : ":asc")).collect(Collectors.joining(","))
                + " " + offset + " " + limit);
        Comparator<Ticket> comparator = comparator(order);
        return store.filter(t -> t.mergedInto() == null && queue.equals(t.queue()), comparator).stream()
                .skip(Math.max(0, offset)).limit(Math.max(0, limit)).toList();
    }

    /** Сколько заявок в очереди (без слитых дублей). */
    public int countInQueue(String queue) {
        log.add("queue-count " + queue);
        return store.filter(t -> t.mergedInto() == null && queue.equals(t.queue()), BY_NUMBER).size();
    }

    /** Свободные заявки очереди: {@code new} или {@code open} без исполнителя, старые сначала. */
    public List<Ticket> unassigned(String queue) {
        log.add("unassigned " + queue);
        return store.filter(t -> t.mergedInto() == null && queue.equals(t.queue()) && t.assignee() == null
                        && (t.status() == TicketStatus.NEW || t.status() == TicketStatus.OPEN),
                Comparator.comparing(Ticket::createdAt).thenComparing(BY_NUMBER));
    }

    /** Заявки оператора-исполнителя по номеру (без слитых дублей). */
    public List<Ticket> assignedTo(long operator) {
        log.add("assigned " + operator);
        return store.filter(t -> t.mergedInto() == null && Long.valueOf(operator).equals(t.assignee()), BY_NUMBER);
    }

    /** Все заявки клиента по номеру, слитые дубли тоже (стёртых нет). */
    public List<Ticket> ofCustomer(String customer) {
        log.add("customer-tickets " + customer);
        return store.filter(t -> customer.equals(t.requester().customer()), BY_NUMBER);
    }

    /** Заявки по отбору, по номеру; слитые дубли не входят. */
    public List<Ticket> select(TicketQuery query) {
        log.add("select " + query.brand() + " " + query.queue() + " " + query.status() + " " + query.tag());
        return store.filter(t -> t.mergedInto() == null
                && (query.brand() == null || query.brand().equals(t.brand()))
                && (query.queue() == null || query.queue().equals(t.queue()))
                && (query.status() == null || query.status() == t.status())
                && (query.tag() == null || t.tags().contains(query.tag())), BY_NUMBER);
    }

    /**
     * Заявки, изменённые в момент {@code from} или позже, — «как в базе»: по возрастанию {@code (updatedAt, number)},
     * не больше {@code limit}. Слитые дубли входят, стёртые — нет.
     */
    public List<Ticket> changedSince(Instant from, int limit) {
        log.add("changed " + from + " " + limit);
        return store.filter(t -> !t.updatedAt().isBefore(from),
                Comparator.comparing(Ticket::updatedAt).thenComparing(BY_NUMBER)).stream().limit(Math.max(0, limit)).toList();
    }

    /** Ящик оператора: счётчики по статусам и до {@code first} первых нерешённых заявок. Собирается заново — дорого. */
    public Inbox inbox(long operator, int first) {
        log.add("inbox " + operator + " " + first);
        List<Ticket> mine = store.filter(t -> t.mergedInto() == null && Long.valueOf(operator).equals(t.assignee()), BY_NUMBER);
        Map<TicketStatus, Integer> counts = TicketStore.zeroCounts();
        mine.forEach(t -> counts.merge(t.status(), 1, Integer::sum));
        List<Ticket> top = mine.stream().filter(t -> UNSOLVED.contains(t.status()))
                .sorted(Comparator.comparing(Ticket::priority).reversed().thenComparing(Ticket::createdAt).thenComparing(BY_NUMBER))
                .limit(Math.max(0, first)).toList();
        return new Inbox(operator, Collections.unmodifiableMap(counts), top);
    }

    /** Версия ящика оператора — дёшево: растёт при любом изменении его заявок и при смене исполнителя. */
    public long inboxVersion(long operator) {
        log.add("inbox-version " + operator);
        return store.inboxVersion(operator);
    }

    // ================================================================ изменения

    /** Завести заявку от клиента: статус {@code new}, версия 1; текст черновика — первое сообщение клиента. */
    public Ticket open(TicketDraft draft) { return open(draft, "customer"); }

    /** Завести заявку; {@code actor} — кто завёл (попадёт в журнал). */
    public Ticket open(TicketDraft draft, String actor) {
        log.add("open " + draft.brand());
        return store.open(draft, actor);
    }

    /** Поставить статус — любой из любого. */
    public Ticket setStatus(long number, TicketStatus status, String actor) {
        log.add("status " + number + " " + status);
        return store.setStatus(number, status, actor);
    }

    /** Назначить исполнителя ({@code null} — снять). */
    public Ticket assign(long number, Long operator, String actor) {
        log.add("assign " + number + " " + operator);
        return store.assign(number, operator, actor);
    }

    /** Перевести в другую очередь; событие {@code MOVED} помнит, откуда. */
    public Ticket move(long number, String queue, String actor) {
        log.add("move " + number + " " + queue);
        return store.move(number, queue, actor);
    }

    /** Заменить карточку целиком: приоритет, исполнитель, теги. Версию ядро не сверяет. */
    public Ticket editCard(long number, TicketCard card, String actor) {
        log.add("card " + number);
        return store.editCard(number, card, actor);
    }

    /** Заменить свойства целиком: приоритет, теги, наблюдатели, поля бренда. Версию ядро не сверяет. */
    public Ticket replaceProperties(long number, TicketProperties properties, String actor) {
        log.add("set-properties " + number);
        return store.replaceProperties(number, properties, actor);
    }

    /**
     * Слить дубль в основную заявку. Сообщения дубля переезжают в основную, теги и наблюдатели дубля добавляются
     * к основной; дубль закрывается и помнит основную ({@code mergedInto}); версии обеих растут. Возвращает основную.
     *
     * <p>Отказы: нет заявки — {@link TicketNotFound}, стёрта — {@link TicketErased}, слияние с собой —
     * {@link MergeIntoItself}, дубль уже слит или основная сама слита — {@link TicketMerged} (с номером того, кто
     * слит), основная закрыта — {@link TicketClosed}.
     */
    public Ticket merge(long duplicate, long main, String actor) {
        log.add("merge " + duplicate + " " + main);
        return store.merge(duplicate, main, actor);
    }

    /**
     * Стереть из заявки личные данные: контакты обратившегося, тему, тексты сообщений, адреса и тексты исходящих.
     * Номер клиента остаётся. Долгий вызов: проходит через {@link #scrubGate}. Слитую заявку стереть можно.
     */
    public Ticket scrub(long number) {
        log.add("scrub " + number);
        return store.scrub(number);
    }

    /** Стереть заявку целиком: дальше по номеру — только {@link TicketErased}. */
    public void erase(long number) {
        log.add("erase " + number);
        store.erase(number);
    }

    // ================================================================ внутреннее

    private static final Comparator<Ticket> BY_NUMBER = Comparator.comparingLong(Ticket::number);

    private static Comparator<Ticket> comparator(List<Order> order) {
        Comparator<Ticket> result = (a, b) -> 0;
        for (Order o : order) {
            Comparator<Ticket> field = switch (o.field()) {
                case "number" -> BY_NUMBER;
                case "priority" -> Comparator.comparing(Ticket::priority);
                case "status" -> Comparator.comparing(Ticket::status);
                case "createdAt" -> Comparator.comparing(Ticket::createdAt);
                case "updatedAt" -> Comparator.comparing(Ticket::updatedAt);
                case null, default -> throw new UnknownSortField(o.field());
            };
            result = result.thenComparing(o.descending() ? field.reversed() : field);
        }
        return result.thenComparing(BY_NUMBER);
    }
}
