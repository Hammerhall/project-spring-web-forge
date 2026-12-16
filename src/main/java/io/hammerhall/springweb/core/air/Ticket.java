package io.hammerhall.springweb.core.air;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Билет: номер из 13 цифр ({@code "5552100000001"}), бронь, пассажир ({@code IVANOV/IVAN}), рейс — номер в ядре, код
 * и дата, класс, тарифный код, валюта и тариф, норма багажа, состояние и — у обменянного — номер билета, выписанного
 * взамен.
 */
public record Ticket(String number, String pnr, String passenger, long flightId, String flight, LocalDate date,
                     Cabin cabin, String fareBasis, String currency, BigDecimal fare, Allowance allowance,
                     TicketStatus status, String exchangedFor) {

    /** Норма бесплатного багажа: сколько мест и сколько килограммов в одном месте ({@code 23}). */
    public record Allowance(int pieces, BigDecimal kilos) {}
}
