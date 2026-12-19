package io.hammerhall.springweb.core.sup;

import java.util.ListResourceBundle;

/**
 * Тексты окна чата на сайте бренда — пакет текстов Java ({@link java.util.ResourceBundle}) с базовым именем
 * {@code io.hammerhall.springweb.core.sup.WidgetTexts}. Языки: {@code ru} ({@link WidgetTexts_ru}), {@code en}
 * ({@link WidgetTexts_en}), {@code kk} ({@link WidgetTexts_kk}); базовый пакет — русский, язык центра поддержки.
 *
 * <p>Ключи и аргументы (шаблоны {@link java.text.MessageFormat}):
 * <ul>
 *   <li>{@code greeting} — приветствие; {@code {0}} — название бренда;</li>
 *   <li>{@code queue.online} — операторы на связи; {@code {0}} — сколько человек ждёт, {@code {1}} — примерное
 *       ожидание в минутах;</li>
 *   <li>{@code queue.offline} — операторов на связи нет; без аргументов.</li>
 * </ul>
 * Пакет — только тексты: язык он не выбирает и в журнал обращений не пишет.
 */
public final class WidgetTexts extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
                {"greeting", "Здравствуйте! Вы в чате поддержки {0}."},
                {"queue.online", "Операторы на связи. Перед вами в очереди: {0}, ожидание — около {1} мин."},
                {"queue.offline", "Сейчас операторов нет на связи. Оставьте сообщение — мы ответим письмом."},
        };
    }
}
