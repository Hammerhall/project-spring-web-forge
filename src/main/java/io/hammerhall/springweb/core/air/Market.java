package io.hammerhall.springweb.core.air;

/**
 * Представительство авиакомпании в стране (ISO 3166, {@code AM}): валюта продаж ({@code AMD}), телефон, адрес офиса и
 * язык, на котором представительство отвечает клиентам (тег языка, {@code hy}).
 */
public record Market(String country, String currency, String phone, String address, String language) {}
