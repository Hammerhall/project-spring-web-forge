package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Отзывы покупателей о товарах. */
public final class Reviews {

    /** Состояние отзыва: на проверке, опубликован, скрыт модератором, удалён автором. */
    public enum State { PENDING, PUBLISHED, HIDDEN, DELETED }

    /** Порядок отзывов: сначала новые; сначала полезные (при равной пользе — новые). */
    public enum Order { NEWEST, HELPFUL }

    /**
     * Отзыв: номер, товар, автор (номер клиента), заказ ({@code KR-100001}), оценка 1–5, текст, сколько раз отмечен
     * полезным, состояние, причина скрытия ({@code null} — не скрыт), когда написан, {@code version}.
     */
    public record Review(long id, String sku, long author, String order, int rating, String text, int helpful, State state,
                         String hiddenReason, Instant createdAt, long version) {}

    private final Map<Long, Review> reviews = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(7_001);
    private final CallLog log;
    private final Clock clock;

    public Reviews(CallLog log, Clock clock) { this.log = log; this.clock = clock; }

    /** Для проверки: положить отзыв как есть. */
    public Reviews put(Review r) { reviews.put(r.id(), r); return this; }

    /**
     * Опубликованные отзывы о товаре: до {@code limit}, пропустив {@code offset} первых. Журнал:
     * {@code reviews TV-55 HELPFUL 20 10}.
     */
    public List<Review> page(String sku, Order order, int offset, int limit) {
        log.add("reviews " + sku + " " + order + " " + offset + " " + limit);
        Comparator<Review> newest = Comparator.comparing(Review::createdAt).thenComparingLong(Review::id).reversed();
        Comparator<Review> sort = order == Order.HELPFUL
                ? Comparator.comparingInt(Review::helpful).reversed().thenComparing(newest) : newest;
        return reviews.values().stream().filter(r -> r.sku().equals(sku) && r.state() == State.PUBLISHED)
                .sorted(sort).skip(offset).limit(limit).toList();
    }

    /** Сколько опубликованных отзывов о товаре. Журнал: {@code reviews-count TV-55}. */
    public int count(String sku) {
        log.add("reviews-count " + sku);
        return (int) reviews.values().stream().filter(r -> r.sku().equals(sku) && r.state() == State.PUBLISHED).count();
    }

    /** Отзыв в любом состоянии; нет — {@link NotFound} {@code REVIEW}. Журнал: {@code review 7001}. */
    public Review review(long id) {
        log.add("review " + id);
        return review0(id);
    }

    /** Все отзывы по заказу, в любом состоянии. Журнал: {@code reviews-of KR-100001}. */
    public List<Review> ofOrder(String order) {
        log.add("reviews-of " + order);
        return reviews.values().stream().filter(r -> r.order().equals(order))
                .sorted(Comparator.comparingLong(Review::id)).toList();
    }

    /**
     * Новый отзыв — на проверку. Заказ, товар и повторы ядро не сверяет. Оценка вне 1–5 —
     * {@link IllegalArgumentException}. Журнал: {@code review-add TV-55 KR-100001}.
     */
    public Review add(String sku, long author, String order, int rating, String text) {
        log.add("review-add " + sku + " " + order);
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("оценка — от 1 до 5: " + rating);
        Review r = new Review(ids.getAndIncrement(), sku, author, order, rating, text, 0, State.PENDING, null,
                clock.instant(), 1);
        reviews.put(r.id(), r);
        return r;
    }

    /** Новые оценка и текст — в любом состоянии, состояние не меняется. Журнал: {@code review-rewrite 7001}. */
    public synchronized Review rewrite(long id, int rating, String text) {
        log.add("review-rewrite " + id);
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("оценка — от 1 до 5: " + rating);
        Review o = review0(id);
        Review r = new Review(o.id(), o.sku(), o.author(), o.order(), rating, text, o.helpful(), o.state(), o.hiddenReason(),
                o.createdAt(), o.version() + 1);
        reviews.put(id, r);
        return r;
    }

    /** Модерация: новое состояние и причина ({@code null} — без причины). Журнал: {@code review-moderate 7001 HIDDEN}. */
    public synchronized Review moderate(long id, State state, String reason) {
        log.add("review-moderate " + id + " " + state);
        Review o = review0(id);
        Review r = new Review(o.id(), o.sku(), o.author(), o.order(), o.rating(), o.text(), o.helpful(), state, reason,
                o.createdAt(), o.version() + 1);
        reviews.put(id, r);
        return r;
    }

    private Review review0(long id) {
        Review r = reviews.get(id);
        if (r == null) throw new NotFound(NotFound.Kind.REVIEW, id);
        return r;
    }
}
