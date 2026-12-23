package io.hammerhall.springweb.core.air;

/**
 * Ответ справочной консульства: нужна ли пассажиру виза, чтобы пересесть в аэропорту.
 *
 * @param airport     аэропорт пересадки, код ИАТА
 * @param citizenship гражданство пассажира, код страны из двух букв
 * @param required    нужна ли транзитная виза
 * @param hours       сколько часов можно ждать рейса без визы; {@code null} — без визы нельзя вовсе
 */
public record VisaRule(String airport, String citizenship, boolean required, Integer hours) {}
