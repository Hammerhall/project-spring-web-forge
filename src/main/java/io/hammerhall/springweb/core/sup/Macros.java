package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Макросы операторов — готовые ответы и цепочки действий над заявкой. У каждого бренда свои макросы, имя макроса
 * в бренде одно. Шаблон ответа — текст с метками {@code {{customer.name}}}: при применении ядро подставляет знакомые
 * метки, незнакомые оставляет как есть; правильность шаблона и действий ядро не проверяет.
 */
public final class Macros {

    /** Макрос: номер, бренд, имя, шаблон ответа ({@code null} — без ответа), действия по порядку, версия. */
    public record Macro(long id, String brand, String name, String template, List<MacroAction> actions, long version) {
        public Macro { actions = actions == null ? List.of() : List.copyOf(actions); }
    }

    private final Map<Long, Macro> macros = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final Tickets tickets;
    private volatile Set<String> placeholders = Set.of("customer.name", "ticket.number", "ticket.subject", "brand");
    private volatile Gate gate = Gate.open();

    /** Заявки — те же, что у {@link Tickets}: макрос меняет их. */
    public Macros(CallLog log, Tickets tickets) { this.log = log; this.tickets = tickets; }

    // ---------------------------------------------------------------- для проверки

    /** Для проверки: положить макрос. */
    public Macros put(Macro macro) {
        macros.put(macro.id(), macro);
        ids.accumulateAndGet(macro.id() + 1, Math::max);
        return this;
    }

    /** Для проверки: словарь меток (по умолчанию — {@code customer.name}, {@code ticket.number}, {@code ticket.subject}, {@code brand}). */
    public Macros putPlaceholders(String... names) { placeholders = Set.of(names); return this; }

    /** Для проверки: задержка применения макроса к одной заявке. */
    public Macros gate(Gate gate) { this.gate = gate; return this; }

    // ---------------------------------------------------------------- макросы

    /** Словарь меток шаблона, по алфавиту, без скобок: {@code customer.name}, … */
    public Set<String> placeholders() {
        log.add("placeholders");
        return new TreeSet<>(placeholders);
    }

    /** Новый макрос бренда; имя в бренде занято — {@link MacroNameTaken}. */
    public synchronized Macro create(String brand, String name, String template, List<MacroAction> actions) {
        log.add("create-macro " + brand + " " + name);
        if (taken(brand, name, -1)) throw new MacroNameTaken(brand, name);
        Macro macro = new Macro(ids.getAndIncrement(), brand, name, template, actions, 1);
        macros.put(macro.id(), macro);
        return macro;
    }

    /** Макрос по номеру; нет такого — {@link MacroNotFound}. */
    public Macro macro(long id) {
        log.add("macro " + id);
        return find(id);
    }

    /** Макросы бренда по номеру. */
    public List<Macro> ofBrand(String brand) {
        log.add("macros " + brand);
        return macros.values().stream().filter(m -> m.brand().equals(brand)).sorted(Comparator.comparingLong(Macro::id)).toList();
    }

    /** Заменить имя, шаблон и действия; версия +1. Нет макроса — {@link MacroNotFound}, имя занято — {@link MacroNameTaken}. */
    public synchronized Macro update(long id, String name, String template, List<MacroAction> actions) {
        log.add("update-macro " + id);
        Macro current = find(id);
        if (taken(current.brand(), name, id)) throw new MacroNameTaken(current.brand(), name);
        Macro next = new Macro(id, current.brand(), name, template, actions, current.version() + 1);
        macros.put(id, next);
        return next;
    }

    /** Удалить макрос; нет такого — {@link MacroNotFound}. */
    public synchronized void delete(long id) {
        log.add("delete-macro " + id);
        if (macros.remove(id) == null) throw new MacroNotFound(id);
    }

    // ---------------------------------------------------------------- применение

    /**
     * Применить макрос к заявке: ответ по шаблону (если есть), затем действия по порядку. Долгий вызов: проходит через
     * {@link #gate}. Отказы по порядку проверки: нет макроса — {@link MacroNotFound}; нет заявки, стёрта, слита —
     * {@link TicketNotFound}, {@link TicketErased}, {@link TicketMerged}; макрос другого бренда —
     * {@link MacroOfOtherBrand}; заявка закрыта — {@link TicketClosed}. Возвращает заявку после всех действий.
     */
    public Ticket apply(long ticket, long macroId, String actor) {
        log.add("apply " + ticket + " " + macroId);
        Macro macro = find(macroId);
        Ticket target = tickets.store().live(ticket);
        if (!macro.brand().equals(target.brand())) throw new MacroOfOtherBrand(macroId, macro.brand(), target.brand());
        if (target.status() == TicketStatus.CLOSED) throw new TicketClosed(ticket);
        gate.pass();
        return tickets.store().runMacro(ticket, render(macro.template(), target), macro.actions(), actor);
    }

    /** Выполнить действия без сохранённого макроса (бренд не сверяется). Долгий вызов, отказы — как у {@link #apply}. */
    public Ticket run(long ticket, List<MacroAction> actions, String actor) {
        log.add("run " + ticket);
        Ticket target = tickets.store().live(ticket);
        if (target.status() == TicketStatus.CLOSED) throw new TicketClosed(ticket);
        gate.pass();
        return tickets.store().runMacro(ticket, null, actions, actor);
    }

    // ---------------------------------------------------------------- внутреннее

    private boolean taken(String brand, String name, long except) {
        return macros.values().stream().anyMatch(m -> m.id() != except && m.brand().equals(brand) && m.name().equals(name));
    }

    private Macro find(long id) {
        Macro macro = macros.get(id);
        if (macro == null) throw new MacroNotFound(id);
        return macro;
    }

    private static String render(String template, Ticket ticket) {
        if (template == null) return null;
        String name = ticket.requester().name();
        return template.replace("{{customer.name}}", name == null ? "" : name)
                .replace("{{ticket.number}}", String.valueOf(ticket.number()))
                .replace("{{ticket.subject}}", ticket.subject() == null ? "" : ticket.subject())
                .replace("{{brand}}", ticket.brand());
    }
}
