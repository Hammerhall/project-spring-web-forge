package io.hammerhall.springweb.core.auc;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Журнал посещений сайта. Обращению посетителя выдают номер ({@link #open}), и, пока обращение не закрыто
 * ({@link #close}), каждая строка, которую пишет тот же поток, подписана этим номером. Строка, написанная вне обращения,
 * — без номера.
 */
public final class VisitJournal {

    /** Строка журнала: номер обращения ({@code null} — без номера) и что записано. */
    public record Line(String number, String text) {}

    private final ThreadLocal<String> current = new ThreadLocal<>();
    private final List<Line> lines = new CopyOnWriteArrayList<>();
    private final AtomicInteger next;

    /** Для проверки: журнал, который начинает нумерацию с {@code first}. */
    public VisitJournal(int first) { this.next = new AtomicInteger(first); }

    /** Для проверки: всё, что записано, по порядку. */
    public List<Line> lines() { return List.copyOf(lines); }

    /** Началось обращение: выдать номер и подписывать им строки этого потока. */
    public String open() {
        String number = "v-" + next.getAndIncrement();
        current.set(number);
        return number;
    }

    /** Обращение закончилось: дальше этот поток пишет без номера. */
    public void close() { current.remove(); }

    /** Записать строку. */
    public void write(String text) { lines.add(new Line(current.get(), text)); }
}
