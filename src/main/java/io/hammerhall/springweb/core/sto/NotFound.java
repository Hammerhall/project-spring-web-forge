package io.hammerhall.springweb.core.sto;

/** Ядро не знает такой вещи: {@code kind} — чего не нашлось, {@code key} — по какому ключу искали. */
public final class NotFound extends ShopRefusal {

    /** Чего не нашлось. */
    public enum Kind {
        PRODUCT("товар"), BRAND("бренд"), CATEGORY("раздел каталога"), CITY("город"), BANNER("баннер"),
        CART("корзина"), ORDER("заказ"), PROMO_CODE("промокод"), PROMOTION("акция"), PICKUP_POINT("пункт выдачи"),
        CUSTOMER("клиент"), ADDRESS("адрес"), REVIEW("отзыв"), WARRANTY_CLAIM("гарантийный случай"),
        GIFT_DESIGN("оформление подарочной карты"), TRADE_IN("сдача в зачёт"), STORE_PRICE("цена в магазине"),
        JOB("операция"), MANUAL("инструкция"), SELLER("продавец"), OFFER("предложение"), FLASH_SALE("распродажа"),
        PRICE_ALERT("подписка на цену"), PREORDER("предзаказ"), WAREHOUSE("склад");

        private final String title;

        Kind(String title) { this.title = title; }

        /** По-русски: «товар», «заказ». */
        public String title() { return title; }
    }

    private final Kind kind;
    private final String key;

    public NotFound(Kind kind, Object key) {
        super("не найден(а): " + kind.title() + " " + key);
        this.kind = kind;
        this.key = String.valueOf(key);
    }

    public Kind kind() { return kind; }
    public String key() { return key; }
}
