package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Каталог лотов дома. */
public final class LotCatalog {
    private final Map<Integer, LotCard> cards = new ConcurrentHashMap<>();
    private final CallLog log;

    public LotCatalog(CallLog log) { this.log = log; }

    /** Для проверки: положить карточку. */
    public LotCatalog put(LotCard card) { cards.put(card.number(), card); return this; }

    /** Карточка по номеру; нет такого — {@link LotNotFound}. */
    public LotCard card(int number) {
        log.add("card " + number);
        LotCard c = cards.get(number);
        if (c == null) throw new LotNotFound(number);
        return c;
    }

    /** Новое описание лота — без проверки версии; возвращает карточку с новой версией. */
    public LotCard describe(int number, String title) {
        log.add("describe " + number);
        LotCard c = card0(number);
        LotCard next = new LotCard(c.number(), title, c.department(), c.startPrice(), c.estimateLow(),
                c.estimateHigh(), c.state(), c.version() + 1);
        cards.put(number, next);
        return next;
    }

    private LotCard card0(int number) {
        LotCard c = cards.get(number);
        if (c == null) throw new LotNotFound(number);
        return c;
    }
}
