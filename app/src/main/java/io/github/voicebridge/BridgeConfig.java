package io.github.voicebridge;

final class BridgeConfig {
    static final String SAMSUNG = "com.samsung.android.honeyboard";
    static final String PICKER = "@picker";
    static final String FILE = "bridge";
    static final String TARGET = "target";
    static final String SELECTOR = "selector";
    static final String ENABLED = "enabled";
    static final String DIAGNOSTICS = "diagnostics";

    private BridgeConfig() {}

    static boolean validSelector(String selector) {
        return !selector.startsWith(SAMSUNG + ":") || selector.matches(
                "com\\.samsung\\.android\\.honeyboard:id/[A-Za-z0-9_]+");
    }

    static boolean canAttempt(boolean enabled, String target, String selector) {
        return enabled && !target.isEmpty() && !target.startsWith(SAMSUNG + "/")
                && !selector.isEmpty() && validSelector(selector);
    }

    static boolean matches(String selector, String resource, CharSequence description) {
        if (selector.startsWith(SAMSUNG + ":id/")) {
            return selector.equals(resource);
        }
        return !selector.isEmpty() && description != null && selector.contentEquals(description);
    }

    static boolean isSamsungActive(String active) {
        return active != null && active.startsWith(SAMSUNG + "/");
    }
}
