package io.hammerhall.springweb.core.sup;

import java.time.LocalDate;

/** Этот день уже есть в календаре как нерабочий. */
public final class HolidayExists extends SupportRefusal {
    private final LocalDate date;

    public HolidayExists(LocalDate date) {
        super("нерабочий день уже есть: " + date);
        this.date = date;
    }

    public LocalDate date() { return date; }
}
