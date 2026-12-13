package io.github.batterSamKeyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;

import java.util.UUID;
import java.util.regex.Pattern;

/** The sole field we control well enough to allow experimental auto-start. */
final class PreviewEditor {
    private static final String PACKAGE = "io.github.batterSamKeyboard";
    private static final String PREFIX = PACKAGE + ".preview:";
    private static final Pattern OPTION = Pattern.compile(Pattern.quote(PREFIX)
            + "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private PreviewEditor() {}

    static String newOption() {
        return PREFIX + UUID.randomUUID();
    }

    static String key(EditorInfo info) {
        return info == null ? null : key(info.packageName, info.fieldId, info.inputType, info.privateImeOptions);
    }

    static String key(String packageName, int fieldId, int inputType, String option) {
        int type = inputType & (InputType.TYPE_MASK_CLASS | InputType.TYPE_MASK_VARIATION);
        if (!PACKAGE.equals(packageName) || fieldId <= 0 || type != InputType.TYPE_CLASS_TEXT
                || option == null || !OPTION.matcher(option).matches()) {
            return null;
        }
        return fieldId + ":" + option;
    }
}
