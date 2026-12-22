package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Каталог на языках дома: лоты ({@link Lots}) и их карточки на разных языках. Переводы появляются и правятся, пока
 * каталог уже открыт; новый или исправленный перевод — тоже изменение лота: у лота новая версия. Лот и текст каталог
 * отдаёт не сразу ({@link Gate}): в ответе — то, что было, когда каталог его прочёл.
 */
public final class LotTranslations {

    /** Языки дома по порядку. */
    public static final List<String> HOUSE_LANGUAGES = List.of("ru", "en", "de");

    private final Map<Integer, Set<String>> languages = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Lots lots;
    private final Gate gate;

    public LotTranslations(CallLog log, Lots lots, Gate gate) {
        this.log = log;
        this.lots = lots;
        this.gate = gate;
    }

    /** Для проверки: карточка лота на языке — новая или исправленная; версия лота +1. Нет лота — {@link LotNotFound}. */
    public LotTranslations publish(Lots.LotText text) {
        lots.find(text.number());
        lots.putText(text);
        languages.computeIfAbsent(text.number(), n -> ConcurrentHashMap.newKeySet()).add(text.language());
        lots.change(text.number(), lot -> lot);
        return this;
    }

    /** Версия лота: растёт с каждым изменением лота и любой его карточки. Нет лота — {@link LotNotFound}. */
    public long version(int number) { return lots.version(number); }

    /** На каких языках карточка лота есть сейчас — в порядке дома. Нет лота — {@link LotNotFound}. */
    public List<String> languages(int number) {
        log.add("lot-languages " + number);
        lots.find(number);
        Set<String> own = languages.getOrDefault(number, Set.of());
        return HOUSE_LANGUAGES.stream().filter(own::contains).toList();
    }

    /** Лот целиком, со служебными полями. Нет лота — {@link LotNotFound}. */
    public Lot lot(int number) {
        Lot lot = lots.lot(number);
        gate.pass();
        return lot;
    }

    /** Карточка лота на языке. Нет лота — {@link LotNotFound}; нет карточки на языке — {@link UnknownLanguage}. */
    public Lots.LotText text(int number, String language) {
        Lots.LotText text = lots.text(number, language);
        gate.pass();
        return text;
    }
}
