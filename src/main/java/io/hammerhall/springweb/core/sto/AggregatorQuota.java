package io.hammerhall.springweb.core.sto;

/**
 * Квота открытого прайса из договора с агрегаторами: сколько раз за минуту один агрегатор может получить прайс.
 * Квоту кладёт проверка. Ядро запросов не считает и никому не отказывает: окно, счёт и ответ сверх квоты — забота
 * того, кто отдаёт прайс.
 *
 * @param perMinute сколько прайсов за минуту положено одному агрегатору, не меньше одного
 */
public record AggregatorQuota(int perMinute) {

    public AggregatorQuota {
        if (perMinute < 1) {
            throw new IllegalArgumentException("квота — хотя бы один прайс за минуту: " + perMinute);
        }
    }
}
