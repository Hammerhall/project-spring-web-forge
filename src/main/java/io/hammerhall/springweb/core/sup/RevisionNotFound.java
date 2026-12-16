package io.hammerhall.springweb.core.sup;

/** У статьи нет такой версии. */
public final class RevisionNotFound extends SupportRefusal {
    private final long article;
    private final int revision;

    public RevisionNotFound(long article, int revision) {
        super("у статьи " + article + " нет версии " + revision);
        this.article = article; this.revision = revision;
    }

    public long article() { return article; }
    public int revision() { return revision; }
}
