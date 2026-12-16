package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Регистрация на торги: паддлы, лимиты, задатки. Номер паддла — сквозной по дому, выдаётся по порядку.
 *
 * <p>Части паддла для мобильного приложения — задаток ({@link #depositOf}), выигранные лоты ({@link #wonLots}),
 * черновик счёта ({@link #draftInvoice}) — ядро отдаёт отдельными дорогими обращениями.
 */
public final class Registrations {

    public record Registration(String sale, long client, int paddle, Money limit, Instant at) {}

    /** Паддл для показа как есть: торги, номер, клиент, имя из анкеты, лимит строкой «500000.00». */
    public record Paddle(String sale, int number, long client, String name, String limit) {}

    /** Задаток: каждый вызов {@link #deposit} — настоящее списание. */
    public record Deposit(long id, String sale, long client, Money amount, Instant at) {}

    public record WonLot(int lot, String title, Money hammer) {}

    /** Черновик счёта по паддлу: выигранные лоты, премия дома, итог. */
    public record DraftInvoice(List<WonLot> lines, Money premium, Money total) {}

    private final Map<Integer, Registration> byPaddle = new ConcurrentHashMap<>();
    private final Map<Integer, List<WonLot>> won = new ConcurrentHashMap<>();
    private final Map<Integer, DraftInvoice> drafts = new ConcurrentHashMap<>();
    private final List<Deposit> deposits = new CopyOnWriteArrayList<>();
    private final AtomicInteger paddles = new AtomicInteger(101);
    private final AtomicLong depositIds = new AtomicLong(40_001);
    private final CallLog log;
    private final AuctionClock clock;
    private final Sales sales;
    private final Clients clients;

    public Registrations(CallLog log, AuctionClock clock, Sales sales, Clients clients) {
        this.log = log; this.clock = clock; this.sales = sales; this.clients = clients;
    }

    /** Для проверки: готовая регистрация (паддл — из записи). */
    public Registrations seed(Registration r) { byPaddle.put(r.paddle(), r); return this; }

    /** Для проверки: лоты, выигранные паддлом. */
    public Registrations putWon(int paddle, List<WonLot> lots) { won.put(paddle, List.copyOf(lots)); return this; }

    /** Для проверки: черновик счёта паддла. */
    public Registrations putDraft(int paddle, DraftInvoice draft) { drafts.put(paddle, draft); return this; }

    /** Для проверки: все задатки, как их записало ядро. */
    public List<Deposit> deposits() { return List.copyOf(deposits); }

    /**
     * Зарегистрировать клиента на торги с лимитом ставок. Отказы — по порядку проверки: торгов нет
     * ({@link SaleNotFound}), клиента нет ({@link ClientNotFound}), уже зарегистрирован ({@link AlreadyRegistered}),
     * торги не по плану или уже начались по часам дома ({@link RegistrationClosed}), личность не проверена
     * ({@link IdentityNotVerified}), лимит выше разрешённого клиенту в анкете ({@link LimitTooHigh}; лимита в анкете
     * нет — не ограничен).
     */
    public synchronized Registration register(String sale, long client, Money limit) {
        log.add("register " + sale + " " + client + " " + limit);
        Sale s = sales.find(sale);
        ClientProfile p = clients.find(client);
        Optional<Registration> before = find(sale, client);
        if (before.isPresent()) throw new AlreadyRegistered(sale, client, before.get().paddle());
        if (s.status() != Sale.Status.SCHEDULED || !clock.now().isBefore(s.opensAt())) throw new RegistrationClosed(sale);
        if (!p.identityVerified()) throw new IdentityNotVerified(client);
        if (p.bidLimit() != null && p.bidLimit().isLessThan(limit)) throw new LimitTooHigh(limit, p.bidLimit());
        int paddle = paddles.getAndIncrement();
        while (byPaddle.containsKey(paddle)) paddle = paddles.getAndIncrement();
        Registration r = new Registration(sale, client, paddle, limit, clock.now());
        byPaddle.put(paddle, r);
        return r;
    }

    /** Регистрация клиента на торги, если есть. Нет торгов — {@link SaleNotFound}. */
    public Optional<Registration> registration(String sale, long client) {
        log.add("registration " + sale + " " + client);
        sales.find(sale);
        return find(sale, client);
    }

    /** Чей паддл на торгах. Нет торгов — {@link SaleNotFound}; паддл на них не выдан — {@link PaddleNotFound}. */
    public Paddle paddle(String sale, int number) {
        log.add("paddle " + sale + " " + number);
        sales.find(sale);
        Registration r = byPaddle.get(number);
        if (r == null || !r.sale().equals(sale)) throw new PaddleNotFound(sale, number);
        return view(r);
    }

    /** Паддл по номеру, на каких бы торгах он ни был. Не выдан — {@link PaddleNotFound}. */
    public Paddle paddle(int number) {
        log.add("paddle " + number);
        Registration r = byPaddle.get(number);
        if (r == null) throw new PaddleNotFound(null, number);
        return view(r);
    }

    /** Принять задаток. Каждый вызов — новое списание: ядро повторов не узнаёт. */
    public Deposit deposit(String sale, long client, Money amount) {
        log.add("deposit " + sale + " " + client + " " + amount);
        Deposit d = new Deposit(depositIds.getAndIncrement(), sale, client, amount, clock.now());
        deposits.add(d);
        return d;
    }

    /** Задаток по паддлу — последний принятый на эти торги от этого клиента. Дорого. */
    public Optional<Deposit> depositOf(int paddle) {
        log.add("paddle-deposit " + paddle);
        Registration r = byPaddle.get(paddle);
        if (r == null) throw new PaddleNotFound(null, paddle);
        return deposits.stream().filter(d -> d.sale().equals(r.sale()) && d.client() == r.client())
                .reduce((a, b) -> b);
    }

    /** Лоты, выигранные паддлом. Дорого. */
    public List<WonLot> wonLots(int paddle) {
        log.add("paddle-won " + paddle);
        if (!byPaddle.containsKey(paddle)) throw new PaddleNotFound(null, paddle);
        return won.getOrDefault(paddle, List.of());
    }

    /** Черновик счёта по паддлу; лотов не выиграно — пусто. Дорого. */
    public Optional<DraftInvoice> draftInvoice(int paddle) {
        log.add("paddle-invoice " + paddle);
        if (!byPaddle.containsKey(paddle)) throw new PaddleNotFound(null, paddle);
        return Optional.ofNullable(drafts.get(paddle));
    }

    private Optional<Registration> find(String sale, long client) {
        return byPaddle.values().stream().filter(r -> r.sale().equals(sale) && r.client() == client).findFirst();
    }

    private Paddle view(Registration r) {
        String name = null;
        try { name = clients.find(r.client()).name(); } catch (ClientNotFound ignored) { /* имени нет — поле пустое */ }
        return new Paddle(r.sale(), r.paddle(), r.client(), name, r.limit() == null ? null : r.limit().toString());
    }
}
