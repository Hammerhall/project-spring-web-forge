package io.hammerhall.springweb.core.sto;

/** Раздел нельзя перенести в самого себя или в свой подраздел. */
public final class CategoryCycle extends ShopRefusal {
    private final long category;
    private final long parent;

    public CategoryCycle(long category, long parent) {
        super("раздел " + category + " нельзя перенести в " + parent);
        this.category = category; this.parent = parent;
    }

    public long category() { return category; }
    public long parent() { return parent; }
}
