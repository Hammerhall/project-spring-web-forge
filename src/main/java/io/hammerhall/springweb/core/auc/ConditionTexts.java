package io.hammerhall.springweb.core.auc;

import java.util.ListResourceBundle;

/**
 * Тексты отчётов о сохранности для сайта — пакет сообщений дома (базовое имя
 * {@code io.hammerhall.springweb.core.auc.ConditionTexts}). Этот пакет — русский; {@link ConditionTexts_ru} — тот же
 * русский по имени языка, {@link ConditionTexts_en} — английский. Ключи — те, что лежат в отчётах
 * {@link ConditionReports}: сохранность ({@code condition.*}) и реставрации ({@code restoration.*}); ещё
 * {@code report.missing} — «отчёта нет», аргумент {@code {0}} — номер лота.
 *
 * <p>Пакет — классом, а не файлом {@code .properties}: его читают и {@link java.util.ResourceBundle}, и
 * {@code ResourceBundleMessageSource} Spring; кодировка файлов тут ни при чём.
 */
public class ConditionTexts extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
                {"condition.excellent", "Отличная сохранность"},
                {"condition.good", "Хорошая сохранность"},
                {"condition.fair", "Удовлетворительная сохранность"},
                {"condition.poor", "Нужна реставрация"},
                {"restoration.glued", "Склейка"},
                {"restoration.chips", "Мелкие сколы"},
                {"restoration.gilding", "Подновлена позолота"},
                {"restoration.retouch", "Тонировки"},
                {"restoration.relining", "Холст дублирован"},
                {"restoration.frame", "Рама заменена"},
                {"restoration.varnish", "Лак обновлён"},
                {"report.missing", "Отчёта о сохранности лота {0} нет"},
        };
    }
}
