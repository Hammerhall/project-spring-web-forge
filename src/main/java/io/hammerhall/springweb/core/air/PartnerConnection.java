package io.hammerhall.springweb.core.air;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Рейс партнёра, на который пассажир успевает пересесть.
 *
 * @param flightNumber номер рейса у партнёра
 * @param departsAt    когда вылетает, местное время
 * @param ticketPrice  сколько стоит место
 * @param boardingGate выход на посадку; {@code null} — ещё не назначен
 */
public record PartnerConnection(String flightNumber, LocalDateTime departsAt, BigDecimal ticketPrice, String boardingGate) {

    /**
     * Какая пересадка нужна пассажиру.
     *
     * @param arrivalFlight рейс авиакомпании, которым он прилетает
     * @param arrivesAt     когда прилетает, местное время
     * @param priceLimit    дороже не предлагать
     * @param loyaltyCard   карта пассажира у партнёра; {@code null} — карты нет
     */
    public record Wish(String arrivalFlight, LocalDateTime arrivesAt, BigDecimal priceLimit, String loyaltyCard) {}

    /** Кто знает рейсы партнёра. */
    @FunctionalInterface
    public interface Desk {

        /** Подходящие рейсы, в том порядке, в каком их назвал партнёр; подходящих нет — пустой список. */
        List<PartnerConnection> find(Wish wish);
    }
}
