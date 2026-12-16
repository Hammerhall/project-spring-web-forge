package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Посадочные талоны: по номеру, по штрихкоду, по пассажиру брони — и печать талонов пачкой. Печать долгая:
 * перед каждым талоном ядро проходит {@link Gate}. Каждая печать — новые талоны с новыми номерами.
 */
public final class BoardingPasses {

    private final Map<Long, BoardingPass> passes = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(900_001);
    private final CallLog log;
    private final Gate gate;

    public BoardingPasses(CallLog log, Gate gate) { this.log = log; this.gate = gate; }

    /** Для проверки: положить талон. Он же — образец для печати талона этого пассажира. */
    public BoardingPasses put(BoardingPass pass) { passes.put(pass.id(), pass); return this; }

    /** Талон по номеру; нет — {@link BoardingPassNotFound}. Журнал: {@code pass <номер>}. */
    public BoardingPass pass(long id) {
        log.add("pass " + id);
        BoardingPass pass = passes.get(id);
        if (pass == null) throw new BoardingPassNotFound(String.valueOf(id));
        return pass;
    }

    /** Талон по строке штрихкода (последний с такой строкой); нет — {@link BoardingPassNotFound}. Журнал: {@code pass-barcode <строка>}. */
    public BoardingPass byBarcode(String barcode) {
        log.add("pass-barcode " + barcode);
        return passes.values().stream().filter(p -> Objects.equals(p.barcode(), barcode))
                .max(Comparator.comparingLong(BoardingPass::id))
                .orElseThrow(() -> new BoardingPassNotFound(barcode));
    }

    /**
     * Последний талон пассажира брони (номер — с 1). Брони нет среди талонов — {@link BookingNotFound}, пассажира —
     * {@link PassengerNotFound}. Журнал: {@code pass-of <бронь> <пассажир>}.
     */
    public BoardingPass of(String pnr, int passenger) {
        log.add("pass-of " + pnr + " " + passenger);
        return latest(pnr, passenger);
    }

    /**
     * Напечатать талоны пассажирам брони — по одному на пассажира, в порядке списка, с новыми номерами талонов.
     * Перед каждым талоном — {@link Gate}. Брони или пассажира нет — отказ до печати. Каждый вызов — новая печать.
     * Журнал: {@code issue <бронь> <пассажир>,<пассажир>}.
     */
    public List<BoardingPass> issue(String pnr, List<Integer> passengers) {
        log.add("issue " + pnr + " " + Tables.joined(passengers));
        List<BoardingPass> templates = new ArrayList<>();
        for (Integer passenger : Tables.copy(passengers)) templates.add(latest(pnr, passenger == null ? 0 : passenger));
        List<BoardingPass> issued = new ArrayList<>();
        for (BoardingPass t : templates) {
            gate.pass();
            BoardingPass pass = new BoardingPass(ids.getAndIncrement(), t.ticket(), t.pnr(), t.passenger(), t.name(),
                    t.flight(), t.date(), t.from(), t.to(), t.seat(), t.gate(), t.boardingTime(), t.sequence(),
                    t.barcode());
            passes.put(pass.id(), pass);
            issued.add(pass);
        }
        return List.copyOf(issued);
    }

    private BoardingPass latest(String pnr, int passenger) {
        List<BoardingPass> ofBooking = passes.values().stream().filter(p -> Objects.equals(p.pnr(), pnr)).toList();
        if (ofBooking.isEmpty()) throw new BookingNotFound(pnr);
        Optional<BoardingPass> found = ofBooking.stream().filter(p -> p.passenger() == passenger)
                .max(Comparator.comparingLong(BoardingPass::id));
        return found.orElseThrow(() -> new PassengerNotFound(pnr, passenger));
    }
}
