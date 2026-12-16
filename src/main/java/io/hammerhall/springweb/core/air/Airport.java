package io.hammerhall.springweb.core.air;

import java.time.ZoneId;

/**
 * Аэропорт: код ИАТА ({@code SVO}), код ИКАО ({@code UUEE}), название, город, код города ({@code MOW} — общий для
 * аэропортов одного города), страна (ISO 3166, {@code RU}) и часовой пояс ({@code Europe/Moscow}).
 */
public record Airport(String code, String icao, String name, String city, String cityCode, String country, ZoneId zone) {}
