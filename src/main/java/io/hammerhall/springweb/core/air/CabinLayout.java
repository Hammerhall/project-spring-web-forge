package io.hammerhall.springweb.core.air;

import java.util.List;

/**
 * Схема салона модели самолёта — кресла по рядам, слева направо. Ряды и буквы у моделей свои: у одной модели есть
 * кресло {@code 12F}, у другой — нет.
 */
public record CabinLayout(String model, List<Seat> seats) {

    /** Кресло: код ({@code 12A}), класс, у окна ли, у прохода ли. */
    public record Seat(String code, Cabin cabin, boolean window, boolean aisle) {}
}
