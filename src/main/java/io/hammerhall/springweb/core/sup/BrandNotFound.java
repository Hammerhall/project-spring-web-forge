package io.hammerhall.springweb.core.sup;

/** Такого бренда у службы нет. */
public final class BrandNotFound extends SupportRefusal {
    private final String brand;

    public BrandNotFound(String brand) {
        super("бренд не найден: " + brand);
        this.brand = brand;
    }

    public String brand() { return brand; }
}
