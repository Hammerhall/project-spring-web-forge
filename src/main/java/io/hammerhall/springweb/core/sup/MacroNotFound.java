package io.hammerhall.springweb.core.sup;

/** Такого макроса нет. */
public final class MacroNotFound extends SupportRefusal {
    private final long macro;

    public MacroNotFound(long macro) {
        super("макрос не найден: " + macro);
        this.macro = macro;
    }

    public long macro() { return macro; }
}
