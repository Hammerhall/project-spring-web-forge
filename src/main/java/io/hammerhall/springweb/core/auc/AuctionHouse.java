package io.hammerhall.springweb.core.auc;

import io.hammerhall.springweb.core.CallLog;

/**
 * Дом целиком — для проверки: все службы ядра на одном журнале обращений, одних часах и одной задержке, связанные
 * между собой (зал меняет лоты учёта и пишет журнал торгов, регистрация видит торги и анкеты…). В приложение кладут
 * отдельные службы — те, что нужны задаче, а не сам дом.
 *
 * <p>Службы по образцу ранних задач — {@link LotCatalog}, {@link OnlineLots}, {@link SaleLots}, {@link PhoneDesk},
 * {@link FloorBids} — тоже здесь, но живут своими данными: с учётом лотов {@link Lots} они не связаны.
 */
public final class AuctionHouse {

    private final HouseInfo houseInfo;
    private final Auctioneer auctioneer;
    private final Specialists specialists;
    private final Clients clients;
    private final Notifications notifications;
    private final Watchlist watchlist;
    private final Viewings viewings;
    private final Valuations valuations;
    private final CatalogueSubscriptions catalogueSubscriptions;
    private final Consignments consignments;
    private final Items items;
    private final ConditionReports conditionReports;
    private final Provenance provenance;
    private final PhotoStudio photoStudio;
    private final PhoneRecordings phoneRecordings;
    private final Makers makers;
    private final HammerArchive hammerArchive;
    private final Sales sales;
    private final Registrations registrations;
    private final Lots lots;
    private final SaleJournal saleJournal;
    private final SaleRoom saleRoom;
    private final TimedLots timedLots;
    private final AbsenteeBids absenteeBids;
    private final BidHistory bidHistory;
    private final ReserveDesk reserveDesk;
    private final InvoiceLedger invoiceLedger;
    private final Settlements settlements;
    private final ExchangeRates exchangeRates;
    private final LotCatalog lotCatalog;
    private final OnlineLots onlineLots;
    private final SaleLots saleLots;
    private final PhoneDesk phoneDesk;
    private final FloorBids floorBids;

    private AuctionHouse(CallLog log, AuctionClock clock, Gate gate) {
        houseInfo = new HouseInfo(log, clock);
        auctioneer = new Auctioneer(log);
        specialists = new Specialists(log, clock);
        clients = new Clients(log, clock);
        notifications = new Notifications(log, clock);
        lots = new Lots(log, clock);
        watchlist = new Watchlist(log, clock, lots);
        viewings = new Viewings(log, clock);
        valuations = new Valuations(log, clock);
        catalogueSubscriptions = new CatalogueSubscriptions(log, clock);
        consignments = new Consignments(log, clock, gate);
        items = new Items(log);
        conditionReports = new ConditionReports(log);
        provenance = new Provenance(log, clock);
        photoStudio = new PhotoStudio(log, clock);
        phoneRecordings = new PhoneRecordings(log);
        makers = new Makers(log, clock);
        hammerArchive = new HammerArchive(log);
        sales = new Sales(log);
        registrations = new Registrations(log, clock, sales, clients);
        saleJournal = new SaleJournal(log, clock, sales);
        saleRoom = new SaleRoom(log, lots, saleJournal);
        timedLots = new TimedLots(log, saleJournal);
        absenteeBids = new AbsenteeBids(log, clock);
        bidHistory = new BidHistory(log, gate);
        reserveDesk = new ReserveDesk(log, clock);
        invoiceLedger = new InvoiceLedger(log, clock, gate::pass);
        settlements = new Settlements(log, clock, sales, consignments, gate);
        exchangeRates = new ExchangeRates(log);
        lotCatalog = new LotCatalog(log);
        onlineLots = new OnlineLots(log);
        saleLots = new SaleLots(log);
        phoneDesk = new PhoneDesk(log);
        floorBids = new FloorBids(log, clock, 1);
    }

    /** Дом без задержек: долгие вызовы проходят сразу. */
    public static AuctionHouse open(CallLog log, AuctionClock clock) { return new AuctionHouse(log, clock, Gate.OPEN); }

    /** Дом, где долгие вызовы (оплата, счета, выплаты, опись, история ставок) стоят в задержке {@code gate}. */
    public static AuctionHouse open(CallLog log, AuctionClock clock, Gate gate) { return new AuctionHouse(log, clock, gate); }

    public HouseInfo houseInfo() { return houseInfo; }
    public Auctioneer auctioneer() { return auctioneer; }
    public Specialists specialists() { return specialists; }
    public Clients clients() { return clients; }
    public Notifications notifications() { return notifications; }
    public Watchlist watchlist() { return watchlist; }
    public Viewings viewings() { return viewings; }
    public Valuations valuations() { return valuations; }
    public CatalogueSubscriptions catalogueSubscriptions() { return catalogueSubscriptions; }
    public Consignments consignments() { return consignments; }
    public Items items() { return items; }
    public ConditionReports conditionReports() { return conditionReports; }
    public Provenance provenance() { return provenance; }
    public PhotoStudio photoStudio() { return photoStudio; }
    public PhoneRecordings phoneRecordings() { return phoneRecordings; }
    public Makers makers() { return makers; }
    public HammerArchive hammerArchive() { return hammerArchive; }
    public Sales sales() { return sales; }
    public Registrations registrations() { return registrations; }
    public Lots lots() { return lots; }
    public SaleJournal saleJournal() { return saleJournal; }
    public SaleRoom saleRoom() { return saleRoom; }
    public TimedLots timedLots() { return timedLots; }
    public AbsenteeBids absenteeBids() { return absenteeBids; }
    public BidHistory bidHistory() { return bidHistory; }
    public ReserveDesk reserveDesk() { return reserveDesk; }
    public InvoiceLedger invoiceLedger() { return invoiceLedger; }
    public Settlements settlements() { return settlements; }
    public ExchangeRates exchangeRates() { return exchangeRates; }
    public LotCatalog lotCatalog() { return lotCatalog; }
    public OnlineLots onlineLots() { return onlineLots; }
    public SaleLots saleLots() { return saleLots; }
    public PhoneDesk phoneDesk() { return phoneDesk; }
    public FloorBids floorBids() { return floorBids; }
}
