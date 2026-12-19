package io.github.batterSamKeyboard;

/** One short-lived handoff, independent of dictation and editor content. */
final class ReturnSession {
    static final String CHATTERFLY = "com.tencent.chatterfly.input";
    static final String BEGIN = "beginReturn";
    static final String TAKE = "takeReturn";
    static final String DROP = "dropReturn";
    static final String SOURCE = "source";
    static final String ENABLED = "autoReturn";
    static final String ALWAYS_CHATTERFLY = "alwaysReturnChatterfly";
    static final String KEEP_OPEN = "returnKeepOpen";
    static final String DELAY = "returnDelay";
    static final int DEFAULT_DELAY = 150;
    static final int MAX_DELAY = 1500;
    private static final long START_TIMEOUT = 12_000;

    private String source;
    private String target;
    private long started;

    static boolean supported(String id) {
        return id != null && !id.endsWith("/") && !BridgeConfig.PICKER.equals(id) && BridgeConfig.canRoute(true, id);
    }

    static boolean isHandoff(String from, String to) {
        return (BridgeConfig.isSamsungActive(from) && supported(to))
                || (supported(from) && BridgeConfig.isSamsungActive(to));
    }

    static int delay(int ms) {
        return Math.max(0, Math.min(MAX_DELAY, ms));
    }

    synchronized void begin(String active, String destination, long now) {
        clear();
        if (!BridgeConfig.isSamsungActive(active) || !supported(destination)) return;
        source = active;
        target = destination;
        started = now;
    }

    synchronized String take(String active, String configured, long now) {
        boolean valid = target != null && target.equals(active) && target.equals(configured)
                && now >= started && now - started <= START_TIMEOUT;
        String result = valid ? source : null;
        clear();
        return result;
    }

    synchronized void clear() {
        source = null;
        target = null;
    }
}
