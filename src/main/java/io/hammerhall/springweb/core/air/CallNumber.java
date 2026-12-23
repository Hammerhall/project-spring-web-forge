package io.hammerhall.springweb.core.air;

/**
 * Номер обращения, которое обслуживает этот поток: по нему службы авиакомпании сводят свои журналы. У каждого потока
 * номер свой; не назван — {@code null}.
 */
public final class CallNumber {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private CallNumber() {}

    /** Номер обращения этого потока или {@code null}. */
    public static String current() { return CURRENT.get(); }

    /** Назвать номер этому потоку; {@code null} — снять. */
    public static void set(String number) {
        if (number == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(number);
        }
    }

    /** Снять номер с этого потока. */
    public static void clear() { CURRENT.remove(); }
}
