package io.hammerhall.springweb.core.air;

import java.time.LocalDate;
import java.util.List;

/**
 * Пассажир брони: имя и фамилия латиницей, тип, дата рождения, документ, почта, номер карты лояльности, особые
 * просьбы ({@code "VGML"}, {@code "WCHR"} …) и номер билета (до выписки — {@code null}). Пустые поля — {@code null};
 * ядро данные пассажира не проверяет.
 */
public record Passenger(String firstName, String lastName, PassengerType type, LocalDate birthDate, Document document,
                        String email, String loyalty, List<String> requests, String ticket) {

    /** Документ: вид ({@code PASSPORT}, {@code ID}), номер, страна выдачи (ISO 3166), срок действия. */
    public record Document(String kind, String number, String country, LocalDate expires) {}

    /** Пассажир без документа, почты, карты, просьб и билета. */
    public static Passenger of(String firstName, String lastName, PassengerType type, LocalDate birthDate) {
        return new Passenger(firstName, lastName, type, birthDate, null, null, null, List.of(), null);
    }

    /** Тот же пассажир с документом. */
    public Passenger withDocument(Document value) {
        return new Passenger(firstName, lastName, type, birthDate, value, email, loyalty, requests, ticket);
    }

    /** Тот же пассажир с почтой и картой лояльности. */
    public Passenger withContacts(String newEmail, String newLoyalty) {
        return new Passenger(firstName, lastName, type, birthDate, document, newEmail, newLoyalty, requests, ticket);
    }

    /** Тот же пассажир с особыми просьбами. */
    public Passenger withRequests(List<String> value) {
        return new Passenger(firstName, lastName, type, birthDate, document, email, loyalty, value, ticket);
    }

    /** Тот же пассажир с билетом. */
    public Passenger withTicket(String value) {
        return new Passenger(firstName, lastName, type, birthDate, document, email, loyalty, requests, value);
    }
}
