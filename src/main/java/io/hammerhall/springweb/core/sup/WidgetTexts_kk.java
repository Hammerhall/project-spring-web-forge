package io.hammerhall.springweb.core.sup;

import java.util.ListResourceBundle;

/** Тексты окна чата по-казахски; ключи и аргументы — как в {@link WidgetTexts}. */
public final class WidgetTexts_kk extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
                {"greeting", "Сәлеметсіз бе! Сіз {0} қолдау қызметінің чатындасыз."},
                {"queue.online", "Операторлар байланыста. Кезекте алдыңызда: {0}, күту уақыты — шамамен {1} мин."},
                {"queue.offline", "Қазір байланыста оператор жоқ. Хабарлама қалдырыңыз — біз хатпен жауап береміз."},
        };
    }
}
