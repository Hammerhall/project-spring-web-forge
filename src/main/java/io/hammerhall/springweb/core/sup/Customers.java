package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Клиенты брендов: контакты, настройки уведомлений, согласия на связь. */
public final class Customers {

    /** Клиент. Имя, почта и телефон — личные данные; у забытого клиента их нет ({@code null}). */
    public record Customer(String id, String name, String email, String phone, String language, boolean forgotten) {}

    /**
     * Настройки уведомлений: по каким каналам писать, тихие часы (с {@code quietFrom} до {@code quietTo} по местному
     * времени клиента; оба {@code null} — тихих часов нет), язык писем (тег языка).
     */
    public record Preferences(Set<ConsentChannel> channels, LocalTime quietFrom, LocalTime quietTo, String language) {
        public Preferences { channels = Set.copyOf(channels); }
    }

    /** Согласие на связь по каналу и когда оно дано. */
    public record Consent(ConsentChannel channel, Instant grantedAt) {}

    private final Map<String, Customer> customers = new ConcurrentHashMap<>();
    private final Map<String, Preferences> preferences = new ConcurrentHashMap<>();
    private final Map<String, Map<ConsentChannel, Consent>> consents = new ConcurrentHashMap<>();
    private final CallLog log;
    private final SupportClock clock;

    public Customers(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить клиента. */
    public Customers put(Customer customer) {
        customers.put(customer.id(), customer);
        consents.putIfAbsent(customer.id(), new EnumMap<>(ConsentChannel.class));
        return this;
    }

    /** Для проверки: клиент уже дал согласие по каналу в момент {@code at}. */
    public Customers consent(String customer, ConsentChannel channel, Instant at) {
        synchronized (consents) {
            consents.computeIfAbsent(customer, c -> new EnumMap<>(ConsentChannel.class)).put(channel, new Consent(channel, at));
        }
        return this;
    }

    /** Клиент по номеру; нет такого — {@link CustomerNotFound}. */
    public Customer customer(String id) {
        log.add("customer " + id);
        return find(id);
    }

    /** Настройки уведомлений; клиент их не задавал — без каналов и тихих часов, на языке клиента. */
    public Preferences preferences(String id) {
        log.add("preferences " + id);
        Customer customer = find(id);
        return preferences.getOrDefault(id, new Preferences(Set.of(), null, null, customer.language()));
    }

    /** Заменить настройки уведомлений целиком. Ядро настройки не проверяет. */
    public Preferences setPreferences(String id, Preferences next) {
        log.add("set-preferences " + id);
        find(id);
        preferences.put(id, next);
        return next;
    }

    /** Все согласия клиента, по каналу. */
    public List<Consent> consents(String id) {
        log.add("consents " + id);
        find(id);
        synchronized (consents) {
            return consents.get(id).values().stream().sorted(Comparator.comparing(Consent::channel)).toList();
        }
    }

    /** Есть ли согласие по каналу. */
    public boolean hasConsent(String id, ConsentChannel channel) {
        log.add("consent " + id + " " + channel);
        find(id);
        synchronized (consents) {
            return consents.get(id).containsKey(channel);
        }
    }

    /** Дать согласие по каналу; уже было — прежнее, со старым временем. */
    public Consent grant(String id, ConsentChannel channel) {
        log.add("grant " + id + " " + channel);
        find(id);
        synchronized (consents) {
            return consents.get(id).computeIfAbsent(channel, ch -> new Consent(ch, clock.now()));
        }
    }

    /** Отозвать согласие по каналу; {@code true}, если оно было. */
    public boolean revoke(String id, ConsentChannel channel) {
        log.add("revoke " + id + " " + channel);
        find(id);
        synchronized (consents) {
            return consents.get(id).remove(channel) != null;
        }
    }

    /** Забыть клиента: стереть имя, почту и телефон, снять все согласия и настройки. Заявки клиента — у {@link Tickets}. */
    public Customer forget(String id) {
        log.add("forget " + id);
        Customer customer = find(id);
        Customer forgotten = new Customer(customer.id(), null, null, null, customer.language(), true);
        customers.put(id, forgotten);
        preferences.remove(id);
        synchronized (consents) {
            consents.get(id).clear();
        }
        return forgotten;
    }

    private Customer find(String id) {
        Customer customer = id == null ? null : customers.get(id);
        if (customer == null) throw new CustomerNotFound(id);
        return customer;
    }
}
