package io.hammerhall.springweb.core.sto;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;

/**
 * Преобразователь ответа в накладную — простой текст {@code text/plain} в UTF-8 для принтера на складе. Печатает запись
 * ({@code record}) построчно, «поле: значение»; список записей — одну за другой, через пустую строку. Пустое поле
 * печатается прочерком. Из запроса накладную не читает.
 */
public class WaybillFormat extends AbstractHttpMessageConverter<Object> {

    public WaybillFormat() { super(new MediaType("text", "plain", StandardCharsets.UTF_8)); }

    @Override
    protected boolean supports(Class<?> type) { return type.isRecord() || Collection.class.isAssignableFrom(type); }

    @Override
    public boolean canRead(Class<?> type, MediaType mediaType) { return false; }

    @Override
    protected Object readInternal(Class<?> type, HttpInputMessage message) {
        throw new HttpMessageNotReadableException("Накладную магазин не читает", message);
    }

    @Override
    protected void writeInternal(Object answer, HttpOutputMessage message) throws IOException {
        Collection<?> sheets = answer instanceof Collection<?> many ? many : List.of(answer);
        String text = "НАКЛАДНАЯ\n" + String.join("\n", sheets.stream().map(WaybillFormat::sheet).toList());
        message.getBody().write(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String sheet(Object item) {
        if (!item.getClass().isRecord()) {
            return item + "\n";
        }
        StringBuilder sheet = new StringBuilder();
        for (RecordComponent field : item.getClass().getRecordComponents()) {
            Object value;
            try {
                value = field.getAccessor().invoke(item);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Поле " + field.getName() + " не прочитать", e);
            }
            sheet.append(field.getName()).append(": ").append(value == null ? "—" : value).append('\n');
        }
        return sheet.toString();
    }
}
