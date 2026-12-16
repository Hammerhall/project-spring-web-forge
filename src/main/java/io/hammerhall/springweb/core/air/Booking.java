package io.hammerhall.springweb.core.air;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Бронь (PNR): код из шести знаков, состояние, пассажиры, перелёты, цена, агентство, продавшее бронь, и его
 * комиссия (бронь с сайта — {@code null}), когда создана, до какого момента держится без оплаты ({@code null} — не
 * держится) и версия: ставит ядро, каждая перемена брони — +1.
 */
public record Booking(String pnr, BookingStatus status, List<Passenger> passengers, List<Segment> segments, Fare fare,
                      String agency, BigDecimal commission, Instant created, Instant holdUntil, long version) {}
