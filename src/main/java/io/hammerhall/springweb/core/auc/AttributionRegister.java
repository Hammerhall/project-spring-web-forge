package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Реестр атрибуций отдела живописи: карточка картины — мастер, уверенность атрибуции, датировка, происхождение.
 * Реестр отвечает не сразу ({@link Gate}): карточка в ответе — такая, какой она была, когда реестр её прочёл.
 * Записывает он карточку целиком, как сказано: правил дома и версии не проверяет, версию ставит сам.
 */
public final class AttributionRegister {

    /**
     * Карточка картины.
     *
     * @param item       номер вещи
     * @param maker      имя мастера; {@code null} — не указан
     * @param confidence уверенность атрибуции: {@code SIGNED}, {@code ATTRIBUTED}, {@code CIRCLE}, {@code SCHOOL},
     *                   {@code AFTER}; {@code null} — не указана
     * @param dating     датировка, как её пишет эксперт; {@code null} — не указана
     * @param provenance прежние владельцы по порядку; неизвестны — пустой список
     * @param version    версия карточки, её ведёт реестр
     */
    public record Card(long item, String maker, String confidence, String dating, List<String> provenance,
                       long version) {
        public Card {
            provenance = provenance == null ? List.of() : List.copyOf(provenance);
        }
    }

    private final Map<Long, Card> cards = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Gate gate;

    public AttributionRegister(CallLog log, Gate gate) {
        this.log = log;
        this.gate = gate;
    }

    /** Для проверки: положить карточку как есть. */
    public AttributionRegister put(Card card) { cards.put(card.item(), card); return this; }

    /** Для проверки: карточка сейчас — без задержки и без записи в журнал обращений. */
    public Card now(long item) { return find(item); }

    /** Карточка картины. Нет — {@link ItemNotFound} сразу, без задержки. */
    public Card card(long item) {
        log.add("register-card " + item);
        Card card = find(item);
        gate.pass();
        return card;
    }

    /** Записать карточку целиком: прежняя пропадает, версия +1. Нет карточки — {@link ItemNotFound}. */
    public synchronized Card save(Card card) {
        log.add("register-save " + card.item());
        Card next = new Card(card.item(), card.maker(), card.confidence(), card.dating(), card.provenance(),
                find(card.item()).version() + 1);
        cards.put(next.item(), next);
        return next;
    }

    private Card find(long item) {
        Card card = cards.get(item);
        if (card == null) throw new ItemNotFound(item);
        return card;
    }
}
