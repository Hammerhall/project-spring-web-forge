package io.hammerhall.springweb.core.sup;

/** Макрос другого бренда: к заявке своего бренда его не применить. */
public final class MacroOfOtherBrand extends SupportRefusal {
    private final long macro;
    private final String macroBrand;
    private final String ticketBrand;

    public MacroOfOtherBrand(long macro, String macroBrand, String ticketBrand) {
        super("макрос " + macro + " бренда " + macroBrand + " к заявке бренда " + ticketBrand);
        this.macro = macro; this.macroBrand = macroBrand; this.ticketBrand = ticketBrand;
    }

    public long macro() { return macro; }
    public String macroBrand() { return macroBrand; }
    public String ticketBrand() { return ticketBrand; }
}
