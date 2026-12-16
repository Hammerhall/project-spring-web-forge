package io.hammerhall.springweb.core.sup;

/** Такой статьи в базе знаний нет (по номеру или по адресу-slug). */
public final class ArticleNotFound extends SupportRefusal {
    private final String article;

    public ArticleNotFound(String article) {
        super("статья не найдена: " + article);
        this.article = article;
    }

    public String article() { return article; }
}
