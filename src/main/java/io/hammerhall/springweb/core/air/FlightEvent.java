package io.hammerhall.springweb.core.air;

import java.time.Instant;

/**
 * Событие рейса в журнале: номер в журнале рейса (с 1, подряд), номер рейса в ядре, вид, значение (по виду, может
 * быть {@code null}) и время события по часам ядра.
 */
public record FlightEvent(long id, long flight, FlightEventKind kind, String value, Instant at) {}
