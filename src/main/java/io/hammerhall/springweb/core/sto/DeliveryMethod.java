package io.hammerhall.springweb.core.sto;

import java.util.Objects;

/** Способ получения заказа: курьер, пункт выдачи или постамат. */
public sealed interface DeliveryMethod {

    /** Курьер: город, адрес и интервал доставки строкой ({@code "10:00-14:00"}). */
    record Courier(String city, String address, String interval) implements DeliveryMethod {
        public Courier { Objects.requireNonNull(city, "city"); Objects.requireNonNull(address, "address"); }
    }

    /** Пункт выдачи по коду ({@code P-104}). */
    record Pickup(String point) implements DeliveryMethod {
        public Pickup { Objects.requireNonNull(point, "point"); }
    }

    /** Постамат: код ячейки ({@code L-77-031}). */
    record Locker(String cell) implements DeliveryMethod {
        public Locker { Objects.requireNonNull(cell, "cell"); }
    }
}
