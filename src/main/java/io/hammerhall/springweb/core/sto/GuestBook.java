package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Гостевая книга магазина: отзывы и адреса, с которых их оставили. Пределов книга не знает. Адрес для неё — просто
 * строка: сколько отзывов оставлено с адреса, она считает по точному совпадению строк.
 */
public final class GuestBook {

    /** Отзыв: с какого адреса, кто подписался, что написал и когда. */
    public record Entry(String address, String author, String text, Instant at) {}

    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private final CallLog log;
    private final Clock clock;

    public GuestBook(CallLog log, Clock clock) {
        this.log = log;
        this.clock = clock;
    }

    /** Сколько отзывов с этого адреса оставлено сегодня. Журнал: {@code guest-today <адрес>}. */
    public int writtenToday(String address) {
        log.add("guest-today " + address);
        LocalDate today = day(clock.instant());
        return (int) entries.stream().filter(e -> e.address().equals(address) && day(e.at()).equals(today)).count();
    }

    /** Записать отзыв. Журнал: {@code guest-write <адрес>}. */
    public Entry write(String address, String author, String text) {
        log.add("guest-write " + address);
        Entry entry = new Entry(address, author, text, clock.instant());
        entries.add(entry);
        return entry;
    }

    /** Для проверки: все отзывы по порядку. */
    public List<Entry> entries() { return List.copyOf(entries); }

    private static LocalDate day(Instant at) { return at.atZone(ZoneOffset.UTC).toLocalDate(); }
}
