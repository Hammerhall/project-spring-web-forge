package io.hammerhall.springweb.core.sto;

/**
 * Задержка медленной службы: вызов стоит в {@link #pass}, пока его не отпустят. Сколько службе думать и кого ждать,
 * решает проверка; настоящего сна в ядре нет.
 */
@FunctionalInterface
public interface Gate {

    /** Без задержки. */
    Gate OPEN = service -> {};

    /** Пройти ворота; {@code service} — какая служба в них стоит. */
    void pass(String service);
}
