package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Уведомления клиентам и комитентам. Номер уведомления растёт по дому (сырьё для лент: «всё после номера N»).
 * Подписчики клиента получают каждое новое уведомление в потоке того, кто его отправил; прошлых подписка не
 * присылает — их читают {@link #after}.
 */
public final class Notifications {

    public record Notice(long id, long client, String kind, String text, Instant at, boolean read) {}

    private static final class Listener {
        final long client;
        final Consumer<Notice> consumer;
        Listener(long client, Consumer<Notice> consumer) { this.client = client; this.consumer = consumer; }
    }

    private final Map<Long, Notice> notices = new ConcurrentHashMap<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final AuctionClock clock;

    public Notifications(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить уведомление (номера новых пойдут дальше самого большого). */
    public synchronized Notifications put(Notice n) {
        notices.put(n.id(), n);
        ids.updateAndGet(next -> Math.max(next, n.id() + 1));
        return this;
    }

    /**
     * Уведомления клиента по номеру. {@code unread}: {@code null} — все, {@code true} — только непрочитанные,
     * {@code false} — только прочитанные.
     */
    public List<Notice> list(long client, Boolean unread) {
        log.add("notices " + client + " " + (unread == null ? "all" : unread ? "unread" : "read"));
        return notices.values().stream().filter(n -> n.client() == client)
                .filter(n -> unread == null || n.read() != unread)
                .sorted(Comparator.comparingLong(Notice::id)).toList();
    }

    /** Уведомления клиента с номером больше {@code id}, по номеру. */
    public List<Notice> after(long client, long id) {
        log.add("notices-after " + client + " " + id);
        return notices.values().stream().filter(n -> n.client() == client && n.id() > id)
                .sorted(Comparator.comparingLong(Notice::id)).toList();
    }

    /** Отправить уведомление: новый номер, разослать подписчикам клиента. */
    public Notice notify(long client, String kind, String text) {
        log.add("notify " + client + " " + kind);
        Notice n;
        synchronized (this) {
            n = new Notice(ids.getAndIncrement(), client, kind, text, clock.now(), false);
            notices.put(n.id(), n);
        }
        for (Listener l : listeners) {
            if (l.client != client) continue;
            log.add("notice-deliver " + client + " " + n.id());
            try {
                l.consumer.accept(n);
            } catch (RuntimeException e) {
                log.add("notice-error " + client + " " + n.id());
            }
        }
        return n;
    }

    /** Отметить прочитанным. Чужого или неизвестного уведомления ядро не трогает. */
    public void markRead(long client, long id) {
        log.add("notice-read " + client + " " + id);
        notices.computeIfPresent(id, (k, n) -> n.client() != client ? n
                : new Notice(n.id(), n.client(), n.kind(), n.text(), n.at(), true));
    }

    /** Подписка на новые уведомления клиента. */
    public Subscription subscribe(long client, Consumer<Notice> listener) {
        log.add("notices-subscribe " + client);
        Listener own = new Listener(client, listener);
        listeners.add(own);
        return () -> {
            if (listeners.remove(own)) log.add("notices-unsubscribe " + client);
        };
    }

    /** Для проверки: сколько подписок клиента открыто. */
    public int subscribers(long client) {
        return (int) listeners.stream().filter(l -> l.client == client).count();
    }
}
