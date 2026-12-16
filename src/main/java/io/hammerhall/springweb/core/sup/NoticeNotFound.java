package io.hammerhall.springweb.core.sup;

/** У бренда нет уведомления этого вида ни на одном языке. */
public final class NoticeNotFound extends SupportRefusal {
    private final String brand;
    private final String kind;

    public NoticeNotFound(String brand, String kind) {
        super("у бренда " + brand + " нет уведомления " + kind);
        this.brand = brand; this.kind = kind;
    }

    public String brand() { return brand; }
    public String kind() { return kind; }
}
