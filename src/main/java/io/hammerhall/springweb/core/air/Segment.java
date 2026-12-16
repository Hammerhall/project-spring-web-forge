package io.hammerhall.springweb.core.air;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Перелёт в брони: номер рейса в ядре, код рейса ({@code "SU1402"}), дата вылета, откуда, куда, моменты вылета и
 * прилёта по расписанию, класс, модель самолёта, состояние и места пассажиров — по порядку пассажиров брони
 * ({@code seats.get(0)} — место первого; без места — {@code null}).
 */
public record Segment(long flightId, String flight, LocalDate date, String from, String to, Instant departure,
                      Instant arrival, Cabin cabin, String model, SegmentStatus status, List<String> seats) {}
