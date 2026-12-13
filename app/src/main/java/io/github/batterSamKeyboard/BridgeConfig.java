package io.github.batterSamKeyboard;

final class BridgeConfig {
    static final String SAMSUNG = "com.samsung.android.honeyboard";
    static final String PICKER = "@picker";
    static final String FILE = "bridge";
    static final String TARGET = "target";
    static final String TARGET_MIC = "target_mic";
    static final String PREVIEW_AUTO_START = "preview_auto_start";
    static final String SELECTOR = "selector";
    static final String ENABLED = "enabled";
    static final String DIAGNOSTICS = "diagnostics";

    private BridgeConfig() {}

    static boolean validSelector(String selector) {
        return !selector.startsWith(SAMSUNG + ":") || selector.matches(
                "com\\.samsung\\.android\\.honeyboard:id/[A-Za-z0-9_]+");
    }

    static boolean canRoute(boolean enabled, String target) {
        return enabled && (PICKER.equals(target) || (!imePackage(target).isEmpty()
                && !SAMSUNG.equals(imePackage(target))));
    }

    static boolean isVoiceButton(String resource, CharSequence description, String label) {
        if ((SAMSUNG + ":id/voice_input").equals(resource)
                || (SAMSUNG + ":id/toolbar_voice_input").equals(resource)) return true;
        return (SAMSUNG + ":id/bee_image_view_frame").equals(resource)
                && description != null && !label.isEmpty() && label.contentEquals(description);
    }

    static boolean canAttempt(boolean enabled, String target, String selector) {
        return enabled && !target.isEmpty() && !target.startsWith(SAMSUNG + "/")
                && !selector.isEmpty() && validSelector(selector);
    }

    static boolean canAutoStart(boolean enabled, boolean optedIn, String target, String mic) {
        String targetPackage = imePackage(target);
        return enabled && optedIn && !targetPackage.isEmpty()
                && !targetPackage.equals(SAMSUNG) && !mic.isEmpty();
    }

    static boolean matches(String selector, String resource, CharSequence description) {
        if (selector.contains(":id/")) {
            return selector.equals(resource);
        }
        return !selector.isEmpty() && description != null && selector.contentEquals(description);
    }

    static String imePackage(String id) {
        int separator = id.indexOf('/');
        return separator > 0 ? id.substring(0, separator) : "";
    }

    static boolean isSamsungActive(String active) {
        return active != null && active.startsWith(SAMSUNG + "/");
    }
}
