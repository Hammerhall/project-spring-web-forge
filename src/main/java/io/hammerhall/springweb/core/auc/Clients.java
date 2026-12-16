package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Клиенты дома: анкеты, выборка для обзвона, расписание клиента, документы перед крупными торгами. */
public final class Clients {

    /**
     * Условия выборки; {@code null} — условия нет. Отделы — клиент подписан хотя бы на один из них; траты — от и до
     * включительно; последняя покупка — строго после даты. Перевёрнутые границы ядро не исправляет: никто не подойдёт.
     */
    public record Filter(Set<String> departments, String city, Money spentFrom, Money spentTo, LocalDate boughtAfter) {
        /** Без условий — все клиенты. */
        public static Filter any() { return new Filter(null, null, null, null, null); }
    }

    /** Строка расписания клиента: торги, просмотр, срок оплаты… {@code end} может быть {@code null}. */
    public record AgendaEntry(String uid, String kind, String title, Instant start, Instant end, String place) {}

    /** Документ клиента, как его записало ядро. */
    public record Document(long id, long client, String filename, String contentType, long size, Instant at) {}

    private final Map<Long, ClientProfile> profiles = new ConcurrentHashMap<>();
    private final Map<Long, List<AgendaEntry>> agendas = new ConcurrentHashMap<>();
    private final Map<Long, List<Document>> documents = new ConcurrentHashMap<>();
    private final AtomicLong documentIds = new AtomicLong(1);
    private final CallLog log;
    private final AuctionClock clock;

    public Clients(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить анкету. */
    public Clients put(ClientProfile profile) { profiles.put(profile.id(), profile); return this; }

    /** Для проверки: расписание клиента. */
    public Clients putAgenda(long client, List<AgendaEntry> entries) { agendas.put(client, List.copyOf(entries)); return this; }

    public ClientProfile profile(long id) {
        log.add("client " + id);
        return find(id);
    }

    /**
     * Сохранить анкету целиком — какой её прислали, все поля, в том числе поля дома; версию ставит ядро. Клиента
     * с номером {@code profile.id()} нет — {@link ClientNotFound}.
     */
    public synchronized ClientProfile save(ClientProfile profile) {
        log.add("client-save " + profile.id());
        ClientProfile before = find(profile.id());
        ClientProfile saved = profile.withVersion(before.version() + 1);
        profiles.put(saved.id(), saved);
        return saved;
    }

    /** Клиенты по условиям — по номеру. */
    public List<ClientProfile> search(Filter f) {
        log.add("clients-search");
        return profiles.values().stream().filter(p -> fits(p, f)).sorted(Comparator.comparingLong(ClientProfile::id))
                .toList();
    }

    /** Расписание клиента по времени начала. */
    public List<AgendaEntry> agenda(long client) {
        log.add("agenda " + client);
        find(client);
        return agendas.getOrDefault(client, List.of()).stream().sorted(Comparator.comparing(AgendaEntry::start)).toList();
    }

    /** Записать документ клиента как есть: тип, размер и имя ядро не проверяет. */
    public Document storeDocument(long client, String filename, String contentType, byte[] content) {
        log.add("document-store " + client + " " + filename);
        find(client);
        Document d = new Document(documentIds.getAndIncrement(), client, filename, contentType, content.length, clock.now());
        documents.computeIfAbsent(client, c -> new CopyOnWriteArrayList<>()).add(d);
        return d;
    }

    /** Документы клиента в порядке записи. */
    public List<Document> documents(long client) {
        log.add("documents " + client);
        find(client);
        return List.copyOf(documents.getOrDefault(client, List.of()));
    }

    // Для соседних служб ядра — без записи в журнал обращений.

    ClientProfile find(long id) {
        ClientProfile p = profiles.get(id);
        if (p == null) throw new ClientNotFound(id);
        return p;
    }

    private static boolean fits(ClientProfile p, Filter f) {
        if (f.departments() != null && !f.departments().isEmpty()
                && (p.subscriptions() == null || Collections.disjoint(f.departments(), p.subscriptions()))) return false;
        if (f.city() != null && (p.address() == null || !f.city().equals(p.address().city()))) return false;
        Money spent = p.spent() == null ? new Money(0) : p.spent();
        if (f.spentFrom() != null && spent.isLessThan(f.spentFrom())) return false;
        if (f.spentTo() != null && f.spentTo().isLessThan(spent)) return false;
        return f.boughtAfter() == null || (p.lastPurchase() != null && p.lastPurchase().isAfter(f.boughtAfter()));
    }
}
