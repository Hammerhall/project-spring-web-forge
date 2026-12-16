package io.hammerhall.springweb.core.sto;

import io.hammerhall.springweb.core.CallLog;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Товары магазина: карточки (со служебными полями), характеристики, комплекты. */
public final class Catalog {

    /**
     * Товар, как его хранит магазин. {@code sku} — код товара (буквы, цифры, дефис), {@code barcode} — штрихкод,
     * {@code article} — артикул продавца, {@code category} — короткое имя раздела. Служебное, не для покупателя:
     * {@code purchasePrice} — закупочная цена, {@code markup} — наценка (доля: 0.25), {@code notes} — пометки
     * сотрудников. {@code limit} — сколько штук в одни руки, {@code promoLimit} — предел на время акции
     * ({@code null} — товар не в акции). {@code version} растёт с каждой правкой товара.
     */
    public record Product(String sku, String title, Brands.Brand brand, String category, String barcode, String article,
                          BigDecimal purchasePrice, BigDecimal markup, String notes, int limit, Integer promoLimit,
                          long version) {}

    /** Характеристика товара: «Диагональ», «55», «дюйм»; {@code unit} может быть {@code null}. */
    public record Spec(String name, String value, String unit) {}

    /** Строка комплекта: товар и сколько штук. */
    public record BundleItem(String sku, String title, int quantity) {}

    /** Комплект: состав и цена комплекта целиком (с НДС). */
    public record Bundle(String code, String title, List<BundleItem> items, BigDecimal price) {}

    private final Map<String, Product> products = new ConcurrentHashMap<>();
    private final Map<String, List<Spec>> specs = new ConcurrentHashMap<>();
    private final Map<String, Bundle> bundles = new ConcurrentHashMap<>();
    private final CallLog log;

    public Catalog(CallLog log) { this.log = log; }

    /** Для проверки: положить (или заменить) товар — как есть, с его версией. */
    public Catalog put(Product product) { products.put(product.sku(), product); return this; }

    /** Для проверки: характеристики товара. */
    public Catalog putSpecs(String sku, List<Spec> list) { specs.put(sku, List.copyOf(list)); return this; }

    /** Для проверки: комплект. */
    public Catalog put(Bundle bundle) { bundles.put(bundle.code(), bundle); return this; }

    /** Товар по коду; нет — {@link NotFound} {@code PRODUCT}. Журнал: {@code product TV-55}. */
    public Product product(String sku) {
        log.add("product " + sku);
        return product0(sku);
    }

    /** Характеристики товара; нет товара — {@link NotFound} {@code PRODUCT}. Журнал: {@code specs TV-55}. */
    public List<Spec> specs(String sku) {
        log.add("specs " + sku);
        product0(sku);
        return specs.getOrDefault(sku, List.of());
    }

    /** Товар по штрихкоду; нет — {@link NotFound} {@code PRODUCT}. Журнал: {@code barcode 4601234567890}. */
    public Product byBarcode(String barcode) {
        log.add("barcode " + barcode);
        return products.values().stream().filter(p -> p.barcode() != null && p.barcode().equals(barcode)).findFirst()
                .orElseThrow(() -> new NotFound(NotFound.Kind.PRODUCT, barcode));
    }

    /** Товар по артикулу продавца; нет — {@link NotFound} {@code PRODUCT}. Журнал: {@code article SM-A55-BLK}. */
    public Product byArticle(String article) {
        log.add("article " + article);
        return products.values().stream().filter(p -> p.article() != null && p.article().equals(article)).findFirst()
                .orElseThrow(() -> new NotFound(NotFound.Kind.PRODUCT, article));
    }

    /** Комплект по коду; ядро такого не знает — пусто. Журнал: {@code bundle school-1}. */
    public Optional<Bundle> bundle(String code) {
        log.add("bundle " + code);
        return Optional.ofNullable(code == null ? null : bundles.get(code));
    }

    private Product product0(String sku) {
        Product p = sku == null ? null : products.get(sku);
        if (p == null) throw new NotFound(NotFound.Kind.PRODUCT, sku);
        return p;
    }
}
