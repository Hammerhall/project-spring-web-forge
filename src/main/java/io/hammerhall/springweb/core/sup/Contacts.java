package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Прошлые обращения по номеру телефона — что видит оператор, когда клиент звонит. */
public final class Contacts {

    /** Обращение: заявка, канал, когда, тема, статус заявки сейчас. */
    public record Contact(long ticket, Channel channel, Instant at, String subject, TicketStatus status) {}

    private final Map<String, List<Contact>> byPhone = new ConcurrentHashMap<>();
    private final CallLog log;

    public Contacts(CallLog log) { this.log = log; }

    /** Для проверки: обращение с номера {@code phone} (номер — строкой как есть, ядро его не приводит). */
    public Contacts put(String phone, Contact contact) {
        byPhone.computeIfAbsent(phone, p -> new CopyOnWriteArrayList<>()).add(contact);
        return this;
    }

    /**
     * До {@code limit} обращений с номера, новые сначала; {@code channel == null} — все каналы. Номера, с которого
     * не звонили, ядро не знает — пустой список.
     */
    public List<Contact> history(String phone, Channel channel, int limit) {
        log.add("contacts " + phone + " " + channel + " " + limit);
        return byPhone.getOrDefault(phone, List.of()).stream()
                .filter(c -> channel == null || c.channel() == channel)
                .sorted(Comparator.comparing(Contact::at).reversed().thenComparing(Contact::ticket, Comparator.reverseOrder()))
                .limit(Math.max(0, limit))
                .toList();
    }
}
