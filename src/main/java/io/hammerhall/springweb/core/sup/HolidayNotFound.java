package io.hammerhall.springweb.core.sup;

import java.time.LocalDate;

/** Такого нерабочего дня в календаре нет. */
public final class HolidayNotFound extends SupportRefusal {
    private final LocalDate date;

    public HolidayNotFound(LocalDate date) {
        super("нерабочего дня нет: " + date);
        this.date = date;
    }

    public LocalDate date() { return date; }
}
