package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import io.hammerhall.springweb.core.sup.Tickets.TicketCard;
import java.util.Objects;
import java.util.function.Function;

/**
 * Стол карточек. Карточку заявки — приоритет, исполнителя, теги — меняют здесь все: и пульты операторов, и
 * автоправило, которое сливает дубли. Стол пускает к карточкам по одному: пока одна правка идёт, другая ждёт. Заявки —
 * те же, что у {@link Tickets}.
 */
public final class CardDesk {

    private final CallLog log;
    private final Tickets tickets;
    private final Object turn = new Object();
    private volatile Gate gate = Gate.open();

    public CardDesk(CallLog log, Tickets tickets) { this.log = log; this.tickets = tickets; }

    /** Для проверки: задержка правки — до того, как подойдёт её очередь. */
    public CardDesk gate(Gate gate) { this.gate = gate; return this; }

    /**
     * Изменить карточку заявки. Когда подойдёт очередь, {@code change} получает заявку, какая она в этот миг, и
     * возвращает новую карточку — она записывается целиком. Пока {@code change} работает, карточки больше никто не
     * меняет и заявки не сливает. Вернул {@code null} — карточка остаётся как есть; бросил исключение — тоже, а
     * исключение получит тот, кто звал.
     *
     * <p>Отказы: нет заявки — {@link TicketNotFound}, стёрта — {@link TicketErased}, слита — {@link TicketMerged};
     * {@code change} тогда не вызывается. Возвращает заявку после правки.
     */
    public Ticket edit(long number, String actor, Function<Ticket, TicketCard> change) {
        Objects.requireNonNull(change, "change");
        log.add("edit-card " + number);
        gate.pass();
        synchronized (turn) {
            Ticket now = tickets.store().live(number);
            TicketCard next = change.apply(now);
            return next == null ? tickets.store().ticket(number) : tickets.store().editCard(number, next, actor);
        }
    }

    /**
     * Автоправило: слить дубль в основную заявку — в свою очередь, как любая правка. Что происходит с заявками и какие
     * бывают отказы — как у {@link Tickets#merge}. Возвращает основную.
     */
    public Ticket absorb(long duplicate, long main) {
        log.add("absorb " + duplicate + " " + main);
        synchronized (turn) {
            return tickets.store().merge(duplicate, main, "auto-rule");
        }
    }
}
