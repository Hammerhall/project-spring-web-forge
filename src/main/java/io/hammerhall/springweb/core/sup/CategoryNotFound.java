package io.hammerhall.springweb.core.sup;

/** У бренда нет такой категории обращений. */
public final class CategoryNotFound extends SupportRefusal {
    private final String brand;
    private final String code;

    public CategoryNotFound(String brand, String code) {
        super("категория не найдена: " + brand + "/" + code);
        this.brand = brand; this.code = code;
    }

    public String brand() { return brand; }
    public String code() { return code; }
}
