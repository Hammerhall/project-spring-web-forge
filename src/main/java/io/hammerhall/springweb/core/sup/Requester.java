package io.hammerhall.springweb.core.sup;

/**
 * Кто обратился: номер клиента и его контакты из обращения. Имя, почта и телефон — личные данные; после стирания
 * их нет ({@code null}), номер клиента остаётся.
 */
public record Requester(String customer, String name, String email, String phone) {

    /** Только номер клиента, без контактов. */
    public static Requester of(String customer) { return new Requester(customer, null, null, null); }
}
