package io.hammerhall.springweb.core.air;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Посадочный талон: номер талона, билет, бронь и номер пассажира в ней (с 1), имя ({@code IVANOV/IVAN}), рейс
 * ({@code "SU1402"}), дата вылета, откуда, куда, кресло, выход, начало посадки, порядковый номер регистрации и строка
 * штрихкода — её читают сканеры и киоски.
 */
public record BoardingPass(long id, String ticket, String pnr, int passenger, String name, String flight,
                           LocalDate date, String from, String to, String seat, String gate, Instant boardingTime,
                           int sequence, String barcode) {}
