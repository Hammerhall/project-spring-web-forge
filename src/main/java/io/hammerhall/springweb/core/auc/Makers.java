package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Справочник мастеров и мануфактур, мастер сезона и мастера, за которыми следят коллекционеры. */
public final class Makers {

    /** Мастер сезона — для показа как есть: имя, годы жизни, школа, работы на ближайших торгах. */
    public record SeasonHero(String name, Lifespan life, String school, List<Work> works) {}

    /** Годы жизни; {@code died == null} — жив или неизвестно. */
    public record Lifespan(int born, Integer died) {}

    /** Работа на ближайших торгах: эстимейт — строками «60000.00». */
    public record Work(int lot, String title, String sale, String estimateLow, String estimateHigh) {}

    /** Клиент следит за мастером с такого-то времени. */
    public record Follow(long client, long maker, Instant since) {}

    private final Map<Long, Maker> makers = new ConcurrentHashMap<>();
    private final Map<String, Follow> follows = new ConcurrentHashMap<>();
    private volatile SeasonHero hero;
    private final CallLog log;
    private final AuctionClock clock;

    public Makers(CallLog log, AuctionClock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить мастера или мануфактуру. */
    public Makers put(Maker m) { makers.put(m.id(), m); return this; }

    /** Для проверки: мастер сезона. */
    public Makers put(SeasonHero h) { this.hero = h; return this; }

    /** Для проверки: клиент уже следит за мастером. */
    public Makers put(Follow f) { follows.put(key(f.client(), f.maker()), f); return this; }

    public SeasonHero seasonHero() {
        log.add("season-hero");
        if (hero == null) throw new IllegalStateException("мастер сезона не задан");
        return hero;
    }

    /** Мастер по номеру. Нет — {@link MakerNotFound}. */
    public Maker maker(long id) {
        log.add("maker " + id);
        return find(id);
    }

    /** Мастера по номерам — одним обращением; номеров, которых нет, в ответе нет. */
    public Map<Long, Maker> makers(Collection<Long> ids) {
        log.add("makers " + Lots.join(ids));
        Map<Long, Maker> found = new LinkedHashMap<>();
        ids.stream().distinct().sorted().forEach(id -> { Maker m = makers.get(id); if (m != null) found.put(id, m); });
        return found;
    }

    /**
     * Заменить карточку целиком — всеми полями, какие пришли, в том числе пустыми; номер — из адреса, версию ставит
     * ядро. Нет — {@link MakerNotFound}.
     */
    public synchronized Maker replace(long id, Maker card) {
        log.add("maker-replace " + id);
        Maker before = find(id);
        Maker next = new Maker(id, card.kind(), card.name(), card.givenName(), card.familyName(), card.born(),
                card.died(), card.schools(), card.marks(), card.workshopFrom(), card.workshopTo(), before.version() + 1);
        makers.put(id, next);
        return next;
    }

    /** Следить за мастером. Нет мастера — {@link MakerNotFound}; уже следит — {@link AlreadyFollowing}. */
    public synchronized Follow follow(long client, long maker) {
        log.add("follow " + client + " " + maker);
        find(maker);
        if (follows.containsKey(key(client, maker))) throw new AlreadyFollowing(client, maker);
        Follow f = new Follow(client, maker, clock.now());
        follows.put(key(client, maker), f);
        return f;
    }

    /** Перестать следить. Не следит — {@link NotFollowing}. */
    public synchronized Follow unfollow(long client, long maker) {
        log.add("unfollow " + client + " " + maker);
        Follow f = follows.remove(key(client, maker));
        if (f == null) throw new NotFollowing(client, maker);
        return f;
    }

    /** За кем следит клиент — в порядке, в каком начал следить. */
    public List<Follow> followed(long client) {
        log.add("followed " + client);
        return follows.values().stream().filter(f -> f.client() == client)
                .sorted(Comparator.comparing(Follow::since).thenComparingLong(Follow::maker)).toList();
    }

    private Maker find(long id) {
        Maker m = makers.get(id);
        if (m == null) throw new MakerNotFound(id);
        return m;
    }

    private static String key(long client, long maker) { return client + "/" + maker; }
}
