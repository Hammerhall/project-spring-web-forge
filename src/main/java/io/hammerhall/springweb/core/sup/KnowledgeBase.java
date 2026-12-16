package io.hammerhall.springweb.core.sup;

import io.hammerhall.springweb.core.CallLog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * База знаний: статьи брендов с версиями текста и голосами читателей «помогло?».
 *
 * <p>У статьи два счётчика. {@code revision} — номер версии текста: растёт, когда редактор выпускает новый текст
 * ({@link #revise}). {@code version} — номер изменения записи: растёт при любом изменении статьи — новый текст,
 * публикация, голос читателя. Голоса считаются по версиям текста: у каждой версии свои.
 *
 * <p>Заголовки, тексты и теги ядро не проверяет.
 */
public final class KnowledgeBase {

    /** Состояние статьи: черновик, опубликована, в архиве. */
    public enum ArticleState { DRAFT, PUBLISHED, ARCHIVED }

    /** Черновик статьи: адрес ({@code null} — ядро даст {@code article-<номер>}), бренд, язык, заголовок, текст, теги. */
    public record ArticleDraft(String slug, String brand, String language, String title, String body, List<String> tags) {
        public ArticleDraft { tags = tags == null ? List.of() : List.copyOf(tags); }
    }

    /**
     * Статья: номер, адрес, бренд, язык, заголовок, текст, теги, состояние, версия текста, голоса за текущую версию
     * текста («помогло» и «не помогло»), номер изменения записи, когда менялась.
     */
    public record Article(long id, String slug, String brand, String language, String title, String body, List<String> tags,
                          ArticleState state, int revision, int helpful, int notHelpful, long version, Instant updatedAt) {
        public Article { tags = tags == null ? List.of() : List.copyOf(tags); }
    }

    /** Версия текста статьи. */
    public record ArticleRevision(long article, int revision, String title, String body, List<String> tags, Instant at) {
        public ArticleRevision { tags = tags == null ? List.of() : List.copyOf(tags); }
    }

    /** Голоса за одну версию текста. */
    public record Tally(long article, int revision, int helpful, int notHelpful) {}

    private final Map<Long, Article> articles = new HashMap<>();
    private final Map<Long, List<ArticleRevision>> revisions = new HashMap<>();
    private final Map<Long, Map<Integer, int[]>> votes = new HashMap<>();
    private long nextId = 1;
    private final CallLog log;
    private final SupportClock clock;

    public KnowledgeBase(CallLog log, SupportClock clock) { this.log = log; this.clock = clock; }

    // ---------------------------------------------------------------- для проверки

    /**
     * Для проверки: положить статью как есть. В истории текстов — её текущий текст; голоса текущей версии — из
     * {@code helpful} и {@code notHelpful}; голосовать можно за любую версию от 1 до текущей.
     */
    public synchronized KnowledgeBase put(Article article) {
        articles.put(article.id(), article);
        revisions.put(article.id(), new ArrayList<>(List.of(new ArticleRevision(article.id(), article.revision(),
                article.title(), article.body(), article.tags(), article.updatedAt()))));
        Map<Integer, int[]> byRevision = new HashMap<>();
        byRevision.put(article.revision(), new int[] {article.helpful(), article.notHelpful()});
        votes.put(article.id(), byRevision);
        nextId = Math.max(nextId, article.id() + 1);
        return this;
    }

    // ---------------------------------------------------------------- чтение

    /** Статья по номеру; нет такой — {@link ArticleNotFound}. */
    public synchronized Article article(long id) {
        log.add("article " + id);
        return find(id);
    }

    /** Статья по адресу; нет такой — {@link ArticleNotFound}. */
    public synchronized Article article(String slug) {
        log.add("article " + slug);
        return find(slug);
    }

    /** Номер текущей версии текста — дёшево, без чтения текста. */
    public synchronized int revision(long id) {
        log.add("revision " + id);
        return find(id).revision();
    }

    /** Номер текущей версии текста по адресу — дёшево, без чтения текста. */
    public synchronized int revision(String slug) {
        log.add("revision " + slug);
        return find(slug).revision();
    }

    /** Все известные версии текста по номеру. */
    public synchronized List<ArticleRevision> revisions(long id) {
        log.add("revisions " + id);
        find(id);
        return List.copyOf(revisions.get(id));
    }

    /** Голоса за версию текста; такой версии не было — {@link RevisionNotFound}. */
    public synchronized Tally tally(long id, int revision) {
        log.add("tally " + id + " " + revision);
        int[] counts = counts(find(id), revision);
        return new Tally(id, revision, counts[0], counts[1]);
    }

    // ---------------------------------------------------------------- изменения

    /** Новый черновик: версия текста 1, версия записи 1. Адрес занят — {@link IllegalArgumentException}. */
    public synchronized Article draft(ArticleDraft draft) {
        log.add("draft " + draft.brand());
        long id = nextId++;
        String slug = draft.slug() == null ? "article-" + id : draft.slug();
        if (articles.values().stream().anyMatch(a -> a.slug().equals(slug))) {
            throw new IllegalArgumentException("адрес статьи занят: " + slug);
        }
        Instant now = clock.now();
        Article article = new Article(id, slug, draft.brand(), draft.language(), draft.title(), draft.body(), draft.tags(),
                ArticleState.DRAFT, 1, 0, 0, 1, now);
        articles.put(id, article);
        revisions.put(id, new ArrayList<>(List.of(new ArticleRevision(id, 1, draft.title(), draft.body(), draft.tags(), now))));
        votes.put(id, new HashMap<>());
        return article;
    }

    /** Выпустить новую версию текста: версия текста +1, версия записи +1, голосов у новой версии нет. Версию не сверяет. */
    public synchronized Article revise(long id, String title, String body, List<String> tags) {
        log.add("revise " + id);
        Article a = find(id);
        Instant now = clock.now();
        int revision = a.revision() + 1;
        revisions.get(id).add(new ArticleRevision(id, revision, title, body, tags, now));
        return store(new Article(id, a.slug(), a.brand(), a.language(), title, body, tags, a.state(), revision, 0, 0,
                a.version() + 1, now));
    }

    /** Опубликовать: версия записи +1. */
    public synchronized Article publish(long id) {
        log.add("publish " + id);
        return state(find(id), ArticleState.PUBLISHED);
    }

    /** Убрать в архив: версия записи +1. */
    public synchronized Article archive(long id) {
        log.add("archive " + id);
        return state(find(id), ArticleState.ARCHIVED);
    }

    /**
     * Добавить один голос за версию текста ({@code helpful} — «помогло»). Каждый вызов — ещё один голос; версия записи
     * +1. Версии от 1 до текущей; другой — {@link RevisionNotFound}.
     */
    public synchronized Article vote(long id, int revision, boolean helpful) {
        log.add("vote " + id + " " + revision + " " + (helpful ? "yes" : "no"));
        return recount(find(id), revision, helpful, +1);
    }

    /** Снять один голос с версии текста (меньше нуля не бывает); версия записи +1. */
    public synchronized Article unvote(long id, int revision, boolean helpful) {
        log.add("unvote " + id + " " + revision + " " + (helpful ? "yes" : "no"));
        return recount(find(id), revision, helpful, -1);
    }

    // ---------------------------------------------------------------- внутреннее

    private Article recount(Article a, int revision, boolean helpful, int delta) {
        int[] counts = counts(a, revision);
        int slot = helpful ? 0 : 1;
        counts[slot] = Math.max(0, counts[slot] + delta);
        int[] current = counts(a, a.revision());
        return store(new Article(a.id(), a.slug(), a.brand(), a.language(), a.title(), a.body(), a.tags(), a.state(),
                a.revision(), current[0], current[1], a.version() + 1, clock.now()));
    }

    private int[] counts(Article a, int revision) {
        if (revision < 1 || revision > a.revision()) throw new RevisionNotFound(a.id(), revision);
        return votes.get(a.id()).computeIfAbsent(revision, r -> new int[2]);
    }

    private Article state(Article a, ArticleState state) {
        return store(new Article(a.id(), a.slug(), a.brand(), a.language(), a.title(), a.body(), a.tags(), state,
                a.revision(), a.helpful(), a.notHelpful(), a.version() + 1, clock.now()));
    }

    private Article store(Article article) {
        articles.put(article.id(), article);
        return article;
    }

    private Article find(long id) {
        Article article = articles.get(id);
        if (article == null) throw new ArticleNotFound(String.valueOf(id));
        return article;
    }

    private Article find(String slug) {
        return articles.values().stream().filter(a -> a.slug().equals(slug)).findFirst()
                .orElseThrow(() -> new ArticleNotFound(slug));
    }
}
