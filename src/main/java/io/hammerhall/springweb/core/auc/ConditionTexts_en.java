package io.hammerhall.springweb.core.auc;

import java.util.ListResourceBundle;

/** Тексты отчётов о сохранности на английском; ключи — те же, что в {@link ConditionTexts}. */
public class ConditionTexts_en extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
                {"condition.excellent", "Excellent condition"},
                {"condition.good", "Good condition"},
                {"condition.fair", "Fair condition"},
                {"condition.poor", "Needs restoration"},
                {"restoration.glued", "Glued repair"},
                {"restoration.chips", "Minor chips"},
                {"restoration.gilding", "Regilded"},
                {"restoration.retouch", "Retouching"},
                {"restoration.relining", "Relined canvas"},
                {"restoration.frame", "Frame replaced"},
                {"restoration.varnish", "Revarnished"},
                {"report.missing", "No condition report for lot {0}"},
        };
    }
}
