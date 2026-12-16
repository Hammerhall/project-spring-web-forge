package io.hammerhall.springweb.core.air;

/** Маршрут авиакомпании: откуда и куда (коды аэропортов), расстояние в километрах, время в пути в минутах. */
public record Route(String from, String to, int distanceKm, int minutes) {}
