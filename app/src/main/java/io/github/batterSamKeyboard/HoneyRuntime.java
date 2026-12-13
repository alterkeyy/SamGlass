package io.github.batterSamKeyboard;

import android.content.ContentResolver;
import android.database.ContentObserver;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.PopupWindow;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

final class HoneyRuntime {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean pending = new AtomicBoolean();
    private final InputMethodService ime;
    private final ContentResolver resolver;
    private final Glass glass;
    private final ContentObserver observer = new ContentObserver(main) {
        @Override public void onChange(boolean self) { refresh(); }
    };
    private final boolean voiceSpace;
    private volatile boolean closed;
    private volatile boolean inputReady;
    private final Runnable ready = () -> {
        inputReady = true;
        refresh();
    };

    private Bundle lastStyle;

    void prime(android.content.SharedPreferences cache) {
        if (!cache.getBoolean("glass", false)) return;
        Bundle b = new Bundle();
        cache.getAll().forEach((key, value) -> {
            if (value instanceof Boolean flag) b.putBoolean(key, flag);
            if (value instanceof Integer number) b.putInt(key, number);
        });
        applyStyle(b);
    }

    private void applyStyle(Bundle config) {
        lastStyle = config;
        if (!closed && ime.getWindow() != null && ime.getWindow().getWindow() != null) {
            glass.configure(ime.getWindow().getWindow().getDecorView(), config);
        }
    }

    void onInput() {
        if (lastStyle != null) applyStyle(lastStyle);
        main.removeCallbacks(ready);
        main.postDelayed(ready, 600);
        refresh();
    }
    private String lastStatus;
    private long applied = -1;
    private String previewToken;
    private long lastProbe = -1;

    HoneyRuntime(InputMethodService ime, boolean voiceSpace) {
        this.voiceSpace = voiceSpace;
        this.ime = ime;
        resolver = ime.getContentResolver();
        glass = new Glass(this::status);
        try {
            resolver.registerContentObserver(ModuleConfig.CHANGES, false, observer);
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Live updates unavailable", e);
        }
        refresh();
    }

    void refresh() {
        if (!pending.compareAndSet(false, true)) return;
        WORK.execute(() -> {
            pending.set(false);
            try {
                Bundle b = resolver.call(DictationProvider.URI, "config", null, null);
                if (b == null || !b.containsKey("glass")) return;
                main.post(() -> applyStyle(b));
                if (lastProbe != b.getLong("probe")) {
                    lastProbe = b.getLong("probe");
                    Bundle pong = new Bundle();
                    pong.putLong("reply", lastProbe);
                    pong.putBoolean("voiceSpace", voiceSpace);
                    LocalStats.describe(ime, pong);
                    try {
                        pong.putParcelable(SamsungPages.TOKEN, SamsungPages.create(ime));
                    } catch (RuntimeException ignored) {
                        // Some regional keyboards omit the Chinese dictionary screen.
                    }
                    report(pong);
                }
                String request = b.getString("previewRequest");
                if (request != null && !request.equals(previewToken) && request.matches("[0-9]{1,10}:[a-f0-9-]{36}")) {
                    previewToken = request;
                    String id = request.substring(0, request.indexOf(':'));
                    Bundle result = new Bundle();
                    try {
                        result.putString("words", WordList.inspect(new java.io.File(ime.getDataDir(),
                                "app_sogoudb/celldict/" + id + ".scel")));
                    } catch (java.io.IOException e) {
                        result.putString("words", "无法预览此格式的词库");
                    }
                    resolver.call(DictationProvider.URI, "previewResult", request, result);
                }
                long revision = b.getLong("revision");
                if (!closed && (inputReady || !b.getBoolean("dictionary")) && revision != applied) {
                    Bundle result = CellSync.sync(ime, b);
                    applied = revision;
                    report(result);
                }
            } catch (Exception | LinkageError failure) {
                Log.w("SamGlass", "Settings unavailable", failure);
            }
        });
    }

    void popup(PopupWindow popup) {
        View content = popup.getContentView();
        if (content != null) content.post(() -> {
            if (!closed && popup.isShowing()) glass.popup(content.getRootView());
        });
    }

    private void status(String text) {
        if (text.equals(lastStatus)) return;
        lastStatus = text;
        Log.i("SamGlass", text);
        Bundle result = new Bundle();
        result.putString("effectStatus", text);
        WORK.execute(() -> report(result));
    }

    private void report(Bundle result) {
        try {
            resolver.call(DictationProvider.URI, "report", null, result);
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Cannot report status", e);
        }
    }

    void close() {
        closed = true;
        main.removeCallbacks(ready);
        resolver.unregisterContentObserver(observer);
        glass.clear();
    }
}
