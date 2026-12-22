package io.hammerhall.springweb.core.sto;

/** Предложение уже не той версии, с которой его прочитали: за это время его изменил кто-то другой. */
public final class OfferChanged extends ShopRefusal {
    private final long offer;
    private final long version;

    public OfferChanged(long offer, long version) {
        super("предложение " + offer + " изменилось, теперь его версия — " + version);
        this.offer = offer; this.version = version;
    }

    public long offer() { return offer; }

    /** Версия предложения сейчас. */
    public long version() { return version; }
}
