package io.hammerhall.springweb.core.auc;

/**
 * Расчёта с комитентом нет. Искали либо по номеру расчёта ({@link #id()}), либо по комитенту и торгам
 * ({@link #consignor()}, {@link #sale()}); чего не было в запросе — {@code null}.
 */
public final class SettlementNotFound extends AuctionRefusal {
    private final Long id;
    private final Long consignor;
    private final String sale;

    /** По номеру расчёта. */
    public SettlementNotFound(long id) {
        super("расчёт не найден: " + id);
        this.id = id; this.consignor = null; this.sale = null;
    }

    /** По комитенту и торгам: у комитента не было вещей на этих торгах. */
    public SettlementNotFound(long consignor, String sale) {
        super("расчёта нет: комитент " + consignor + ", торги " + sale);
        this.id = null; this.consignor = consignor; this.sale = sale;
    }

    public Long id() { return id; }
    public Long consignor() { return consignor; }
    public String sale() { return sale; }
}
