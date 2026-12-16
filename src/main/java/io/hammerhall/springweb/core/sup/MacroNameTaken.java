package io.hammerhall.springweb.core.sup;

/** В бренде уже есть макрос с таким именем. */
public final class MacroNameTaken extends SupportRefusal {
    private final String brand;
    private final String name;

    public MacroNameTaken(String brand, String name) {
        super("имя макроса занято в бренде " + brand + ": " + name);
        this.brand = brand; this.name = name;
    }

    public String brand() { return brand; }
    public String name() { return name; }
}
