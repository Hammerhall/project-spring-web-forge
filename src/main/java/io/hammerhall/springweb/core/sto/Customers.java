package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Клиенты магазина: адреса доставки и подписка на рассылку. */
public final class Customers {

    /** Клиент: номер, имя, почта, город. */
    public record Customer(long id, String name, String email, String city) {}

    /** Адрес доставки: номер, город, улица и дом, индекс, получатель, основной ли. */
    public record Address(long id, String city, String street, String postcode, String recipient, boolean main) {}

    /** Подписка на рассылку: почта, частота ({@code daily}, {@code weekly}, …), темы, когда оформлена. */
    public record Newsletter(long customer, String email, String frequency, Set<String> topics, Instant at) {
        public Newsletter { topics = Set.copyOf(topics); }
    }

    /** Больше адресов у клиента не бывает. */
    public static final int MAX_ADDRESSES = 10;

    private final Map<Long, Customer> customers = new ConcurrentHashMap<>();
    private final Map<Long, TreeMap<Long, Address>> addresses = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(3_001);
    private final CallLog log;
    private final Clock clock;

    public Customers(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: клиент. */
    public Customers put(Customer c) { customers.put(c.id(), c); return this; }

    /** Для проверки: адрес клиента как есть. */
    public synchronized Customers put(long customer, Address a) { book(customer).put(a.id(), a); return this; }

    /** Клиент; нет — {@link NotFound} {@code CUSTOMER}. Журнал: {@code customer 7}. */
    public Customer customer(long id) {
        log.add("customer " + id);
        return customer0(id);
    }

    /** Адреса клиента по номеру. Журнал: {@code addresses 7}. */
    public synchronized List<Address> addresses(long customer) {
        log.add("addresses " + customer);
        return List.copyOf(book(customer).values());
    }

    /** Адрес клиента; нет — {@link NotFound} {@code ADDRESS}. Журнал: {@code address 7 3001}. */
    public synchronized Address address(long customer, long id) {
        log.add("address " + customer + " " + id);
        return address0(customer, id);
    }

    /**
     * Новый адрес: номер даёт ядро, первый адрес становится основным, остальные — нет (признак {@code main}
     * черновика не читается). Уже {@link #MAX_ADDRESSES} — {@link AddressLimit}. Город и индекс ядро не проверяет.
     * Журнал: {@code address-add 7}.
     */
    public synchronized Address add(long customer, Address draft) {
        log.add("address-add " + customer);
        TreeMap<Long, Address> book = book(customer);
        if (book.size() >= MAX_ADDRESSES) throw new AddressLimit(MAX_ADDRESSES);
        Address a = new Address(ids.getAndIncrement(), draft.city(), draft.street(), draft.postcode(), draft.recipient(),
                book.isEmpty());
        book.put(a.id(), a);
        return a;
    }

    /** Заменить адрес целиком; номер и признак основного остаются прежними. Журнал: {@code address-replace 7 3001}. */
    public synchronized Address replace(long customer, long id, Address draft) {
        log.add("address-replace " + customer + " " + id);
        Address old = address0(customer, id);
        Address a = new Address(id, draft.city(), draft.street(), draft.postcode(), draft.recipient(), old.main());
        book(customer).put(id, a);
        return a;
    }

    /** Удалить адрес; основной — {@link MainAddressRemoval}. Журнал: {@code address-remove 7 3001}. */
    public synchronized void remove(long customer, long id) {
        log.add("address-remove " + customer + " " + id);
        if (address0(customer, id).main()) throw new MainAddressRemoval(id);
        book(customer).remove(id);
    }

    /** Сделать адрес основным (прежний основной перестаёт им быть). Журнал: {@code address-main 7 3002}. */
    public synchronized Address makeMain(long customer, long id) {
        log.add("address-main " + customer + " " + id);
        address0(customer, id);
        TreeMap<Long, Address> book = book(customer);
        book.replaceAll((k, a) -> new Address(a.id(), a.city(), a.street(), a.postcode(), a.recipient(), k == id));
        return book.get(id);
    }

    /** Подписать на рассылку (повторная подписка заменяет прежнюю). Ничего не проверяет. Журнал: {@code newsletter 7}. */
    public Newsletter subscribe(long customer, String email, String frequency, Set<String> topics) {
        log.add("newsletter " + customer);
        customer0(customer);
        return new Newsletter(customer, email, frequency, topics, clock.instant());
    }

    private Customer customer0(long id) {
        Customer c = customers.get(id);
        if (c == null) throw new NotFound(NotFound.Kind.CUSTOMER, id);
        return c;
    }

    private TreeMap<Long, Address> book(long customer) {
        customer0(customer);
        return addresses.computeIfAbsent(customer, c -> new TreeMap<>());
    }

    private Address address0(long customer, long id) {
        Address a = book(customer).get(id);
        if (a == null) throw new NotFound(NotFound.Kind.ADDRESS, id);
        return a;
    }
}
