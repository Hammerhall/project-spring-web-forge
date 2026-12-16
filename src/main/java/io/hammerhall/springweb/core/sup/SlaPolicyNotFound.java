package io.hammerhall.springweb.core.sup;

/** У бренда нет политики SLA. */
public final class SlaPolicyNotFound extends SupportRefusal {
    private final String brand;

    public SlaPolicyNotFound(String brand) {
        super("нет политики SLA: " + brand);
        this.brand = brand;
    }

    public String brand() { return brand; }
}
