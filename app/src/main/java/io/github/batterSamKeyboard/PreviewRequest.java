package io.github.batterSamKeyboard;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.util.function.Consumer;

/** A short-lived preview request. Neither words nor the result enter shared preferences. */
final class PreviewRequest {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String pending;
    private static Consumer<String> callback;

    static void start(Context c, String id, Consumer<String> display) {
        String token = id + ":" + java.util.UUID.randomUUID();
        callback = display;
        pending = token;
        ModuleConfig.changed(c);
        MAIN.postDelayed(() -> accept(token, "键盘未响应，请打开三星键盘后重试。"), 8000);
    }

    static void fill(Bundle config) { config.putString("previewRequest", pending); }

    static void accept(String token, String text) {
        MAIN.post(() -> {
            if (token == null || !token.equals(pending)) return;
            Consumer<String> display = callback;
            cancel();
            if (display != null) display.accept(text);
        });
    }

    static void cancel() {
        callback = null;
        pending = null;
    }
}
