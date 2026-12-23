package io.hammerhall.springweb.core.sto;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Ремонт глазами магазина: номер квитанции мастерской, состояние её словом ({@code accepted}, {@code in_work},
 * {@code ready}) и день, к которому обещали починить.
 */
public record RepairState(String ticket, String state, LocalDate readyOn) {
    public RepairState { Objects.requireNonNull(ticket, "ticket"); }

    /** Что сдают в ремонт: товар, серийный номер и на что жалуется покупатель. */
    public record Handover(String sku, String serial, String complaint) {}
}
