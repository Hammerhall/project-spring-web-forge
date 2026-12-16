package io.hammerhall.springweb.core.air;

/**
 * Борт авиакомпании: регистрационный номер ({@code RA-73181}), модель, имя борта (у безымянного — {@code null}),
 * год выпуска и число пассажирских мест.
 */
public record Aircraft(String registration, String model, String name, int year, int seats) {}
