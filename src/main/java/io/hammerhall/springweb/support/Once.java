package io.hammerhall.springweb.support;

/**
 * Приложение, одно на все проверки задачи: поднимается перед первой из них. Не поднялось — причину называет каждая
 * проверка. В {@code @BeforeAll} та же ошибка оборвала бы весь прогон, и причина осталась бы только в журнале.
 */
public final class Once implements Runnable {

    private final Runnable start;
    private boolean done;
    private Throwable refusal;

    public Once(Runnable start) { this.start = start; }

    @Override
    public void run() {
        if (!done) {
            done = true;
            try {
                start.run();
            } catch (RuntimeException | Error e) {
                refusal = e;
            }
        }
        if (refusal instanceof Error error) {
            throw error;
        }
        if (refusal != null) {
            throw (RuntimeException) refusal;
        }
    }
}
