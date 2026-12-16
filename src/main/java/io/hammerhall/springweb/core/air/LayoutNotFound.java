package io.hammerhall.springweb.core.air;

/** Нет схемы салона у этой модели самолёта. */
public final class LayoutNotFound extends AirRefusal {
    private final String model;

    public LayoutNotFound(String model) { super("нет схемы салона модели: " + model); this.model = model; }

    public String model() { return model; }
}
