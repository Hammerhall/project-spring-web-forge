package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Билеты: поиск по номеру и обмен на другой рейс. Обмен — долгий ({@link Gate}) и настоящий: каждый удачный вызов
 * {@link #exchange} аннулирует старый билет, выписывает новый и списывает доплату.
 */
public final class Tickets {

    /** Итог обмена: старый билет (уже {@code EXCHANGED}), новый билет и доплата — разница тарифов, не меньше нуля. */
    public record Exchange(Ticket voided, Ticket issued, BigDecimal difference) {}

    private record Price(long flightId, String flight, LocalDate date, BigDecimal fare) {}

    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();
    private final Map<Long, Price> prices = new ConcurrentHashMap<>();
    private final AtomicLong numbers = new AtomicLong(2_100_000_001L);
    private final CallLog log;
    private final Gate gate;

    public Tickets(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: положить билет. */
    public Tickets put(Ticket ticket) { tickets.put(ticket.number(), ticket); return this; }

    /** Для проверки: на рейс можно обменять билет — код рейса, дата и тариф нового билета. */
    public Tickets price(long flightId, String flight, LocalDate date, BigDecimal fare) {
        prices.put(flightId, new Price(flightId, flight, date, fare));
        return this;
    }

    /** Билет по номеру; нет — {@link TicketNotFound}. Журнал: {@code ticket <номер>}. */
    public Ticket ticket(String number) {
        log.add("ticket " + number);
        return find(number);
    }

    /**
     * Обменять билет на рейс {@code flightId}: доплата списывается, старый билет — {@code EXCHANGED} со ссылкой на
     * новый, новый — {@code OPEN} с новым номером. Отказы — до списания: билета нет — {@link TicketNotFound}; уже
     * обменян — {@link TicketExchanged} с номером нового; аннулирован, использован или пассажир на борту —
     * {@link TicketNotExchangeable}; на рейс не меняют — {@link FlightNotFound}. Два обмена одного билета сразу — один
     * проходит, второй получает {@link TicketExchanged}. Журнал: {@code exchange <билет> <рейс>} — каждый вызов;
     * {@code exchanged <старый> <новый> <доплата>} — каждый настоящий обмен (аннулирование, выписка и списание).
     */
    public Exchange exchange(String number, long flightId) {
        log.add("exchange " + number + " " + flightId);
        check(number, flightId);
        gate.pass();
        synchronized (this) {
            Ticket old = check(number, flightId);
            Price price = prices.get(flightId);
            Ticket issued = new Ticket("555" + numbers.getAndIncrement(), old.pnr(), old.passenger(), flightId,
                    price.flight(), price.date(), old.cabin(), old.fareBasis(), old.currency(), price.fare(),
                    old.allowance(), TicketStatus.OPEN, null);
            Ticket voided = new Ticket(old.number(), old.pnr(), old.passenger(), old.flightId(), old.flight(), old.date(),
                    old.cabin(), old.fareBasis(), old.currency(), old.fare(), old.allowance(), TicketStatus.EXCHANGED,
                    issued.number());
            tickets.put(issued.number(), issued);
            tickets.put(voided.number(), voided);
            BigDecimal difference = price.fare().subtract(old.fare() == null ? BigDecimal.ZERO : old.fare());
            if (difference.signum() < 0) difference = BigDecimal.ZERO;
            log.add("exchanged " + old.number() + " " + issued.number() + " " + difference);
            return new Exchange(voided, issued, difference);
        }
    }

    private synchronized Ticket check(String number, long flightId) {
        Ticket ticket = find(number);
        if (ticket.status() == TicketStatus.EXCHANGED) throw new TicketExchanged(number, ticket.exchangedFor());
        if (ticket.status() != TicketStatus.OPEN && ticket.status() != TicketStatus.CHECKED_IN) {
            throw new TicketNotExchangeable(number, ticket.status());
        }
        if (!prices.containsKey(flightId)) throw new FlightNotFound(flightId);
        return ticket;
    }

    private Ticket find(String number) {
        Ticket ticket = Tables.find(tickets, number);
        if (ticket == null) throw new TicketNotFound(number);
        return ticket;
    }
}
