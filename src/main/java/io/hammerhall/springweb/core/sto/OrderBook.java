package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Книга заказов сайта — запись заказа в базу магазина. Книга пишет заказ таким, каким его составил код магазина:
 * цены строк, продавцов, скидку и статус оплаты она не проверяет и не пересчитывает. Сама она только считает итог —
 * сумму строк минус скидку — и даёт номер ({@code KR-500001}, {@code KR-500002}, …) и момент записи по часам ядра.
 */
public final class OrderBook {

    /** Строка заказа: товар, количество, цена за штуку с НДС, продавец. */
    public record Line(String sku, int quantity, BigDecimal price, String seller) {}

    /**
     * Заказ к записи: покупатель, строки, пункт выдачи ({@code null} — без пункта), промокод ({@code null} — без),
     * скидка в рублях ({@code null} — без скидки), статус оплаты строкой.
     */
    public record Draft(long customer, List<Line> lines, String pickupPoint, String promo, BigDecimal discount,
                        String payment) {
        public Draft {
            lines = lines == null ? List.of() : List.copyOf(lines);
        }
    }

    /**
     * Записанный заказ: номер для покупателя, всё из черновика, итог к оплате ({@code total}) и момент записи.
     */
    public record Entry(String number, long customer, List<Line> lines, String pickupPoint, String promo,
                        BigDecimal discount, BigDecimal total, String payment, Instant placedAt) {
        public Entry {
            lines = List.copyOf(lines);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final AtomicLong numbers = new AtomicLong(500_001);
    private final CallLog log;
    private final Clock clock;

    public OrderBook(CallLog log, Clock clock) {
        this.log = log;
        this.clock = clock;
    }

    /**
     * Записать заказ как есть. Итог — сумма «цена × количество» по строкам минус скидка, до копеек; скидка
     * {@code null} — {@code 0.00}. Без строк, строка без товара или без цены, количество меньше одного —
     * {@link IllegalArgumentException}. Каждый вызов — новый заказ. Журнал: {@code order-record 7 2} (покупатель,
     * строк).
     */
    public Entry record(Draft draft) {
        log.add("order-record " + draft.customer() + " " + draft.lines().size());
        if (draft.lines().isEmpty()) throw new IllegalArgumentException("в заказе нет строк");
        BigDecimal sum = BigDecimal.ZERO;
        for (Line line : draft.lines()) {
            if (line == null || line.sku() == null || line.price() == null || line.quantity() <= 0) {
                throw new IllegalArgumentException("строка заказа без товара, цены или количества: " + line);
            }
            sum = sum.add(line.price().multiply(BigDecimal.valueOf(line.quantity())));
        }
        BigDecimal discount = (draft.discount() == null ? BigDecimal.ZERO : draft.discount())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = sum.subtract(discount).setScale(2, RoundingMode.HALF_UP);
        synchronized (entries) {
            Entry entry = new Entry("KR-" + numbers.getAndIncrement(), draft.customer(), draft.lines(),
                    draft.pickupPoint(), draft.promo(), discount, total, draft.payment(), clock.instant());
            entries.add(entry);
            return entry;
        }
    }

    /** Для проверки: записанные заказы по порядку записи (снимок), без журнала. */
    public List<Entry> entries() {
        synchronized (entries) {
            return List.copyOf(entries);
        }
    }
}
