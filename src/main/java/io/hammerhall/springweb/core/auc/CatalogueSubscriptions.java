package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Подписка на бумажные каталоги отделов. У подписки — токен для ссылки «отписаться» в письме; клиент дома может
 * отписаться и по своему номеру.
 */
public final class CatalogueSubscriptions {

    public record Subscriber(long id, String email, String name, String postalAddress, Set<String> departments,
                             String token, Long client, boolean active, Instant at) {}

    /** Строка рассылки: кому и куда слать каталоги каких отделов. */
    public record MailingLine(String name, String postalAddress, List<String> departments) {}

    private final Map<Long, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1);
    private final CallLog log;
    private final AuctionClock clock;

    public CatalogueSubscriptions(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить подписку. */
    public synchronized CatalogueSubscriptions put(Subscriber s) {
        subscribers.put(s.id(), s);
        ids.updateAndGet(next -> Math.max(next, s.id() + 1));
        return this;
    }

    /** Подписать: каждый вызов — новая подписка со своим токеном. {@code client} — {@code null}, если не клиент дома. */
    public Subscriber subscribe(String email, String name, String postalAddress, Set<String> departments, Long client) {
        log.add("catalogue-subscribe " + email);
        long id = ids.getAndIncrement();
        String token = UUID.nameUUIDFromBytes((id + "/" + email).getBytes(StandardCharsets.UTF_8)).toString();
        Subscriber s = new Subscriber(id, email, name, postalAddress, Set.copyOf(departments), token, client, true,
                clock.now());
        subscribers.put(id, s);
        return s;
    }

    /** Отписать по токену из письма. Нет действующей подписки с таким токеном — {@link SubscriptionNotFound}. */
    public synchronized Subscriber unsubscribeByToken(String token) {
        log.add("catalogue-unsubscribe-token " + token);
        Subscriber s = subscribers.values().stream().filter(x -> x.active() && x.token().equals(token)).findFirst()
                .orElseThrow(() -> new SubscriptionNotFound(token));
        return deactivate(s);
    }

    /** Отписать все подписки клиента. Нет действующих — {@link SubscriptionNotFound}. */
    public synchronized List<Subscriber> unsubscribeClient(long client) {
        log.add("catalogue-unsubscribe-client " + client);
        List<Subscriber> own = subscribers.values().stream()
                .filter(x -> x.active() && x.client() != null && x.client() == client).toList();
        if (own.isEmpty()) throw new SubscriptionNotFound(String.valueOf(client));
        return own.stream().map(this::deactivate).toList();
    }

    /** Рассылка: действующие подписки с почтовым адресом, по имени. */
    public List<MailingLine> mailingList() {
        log.add("mailing-list");
        return subscribers.values().stream().filter(s -> s.active() && s.postalAddress() != null)
                .sorted(Comparator.comparing(Subscriber::name).thenComparingLong(Subscriber::id))
                .map(s -> new MailingLine(s.name(), s.postalAddress(), s.departments().stream().sorted().toList()))
                .toList();
    }

    private Subscriber deactivate(Subscriber s) {
        Subscriber off = new Subscriber(s.id(), s.email(), s.name(), s.postalAddress(), s.departments(), s.token(),
                s.client(), false, s.at());
        subscribers.put(s.id(), off);
        return off;
    }
}
