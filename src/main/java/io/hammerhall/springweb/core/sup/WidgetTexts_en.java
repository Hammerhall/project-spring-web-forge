package io.hammerhall.springweb.core.sup;

import java.util.ListResourceBundle;

/** Тексты окна чата по-английски; ключи и аргументы — как в {@link WidgetTexts}. */
public final class WidgetTexts_en extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
                {"greeting", "Hello! You are chatting with {0} support."},
                {"queue.online", "Agents are online. People ahead of you: {0}, expected wait: about {1} min."},
                {"queue.offline", "No agents are online right now. Leave a message and we will reply by email."},
        };
    }
}
