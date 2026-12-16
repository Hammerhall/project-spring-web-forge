package io.hammerhall.springweb.core.air;

/** Пассажир этого кресла уже на борту; {@code first} — та посадка: выход, время, порядковый номер. */
public final class AlreadyBoarded extends AirRefusal {
    private final Boarding.Boarded first;

    public AlreadyBoarded(Boarding.Boarded first) {
        super("пассажир кресла " + first.seat() + " рейса " + first.flight() + " уже на борту");
        this.first = first;
    }

    public Boarding.Boarded first() { return first; }
}
