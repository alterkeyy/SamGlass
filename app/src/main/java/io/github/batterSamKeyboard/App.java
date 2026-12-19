package io.github.batterSamKeyboard;

import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class App extends Application implements XposedServiceHelper.OnServiceListener {
    static volatile boolean connected;
    static volatile java.util.Set<String> grantedScope = java.util.Collections.emptySet();
    private volatile XposedService service;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable publishStyle = this::publishStyle;
    private final SharedPreferences.OnSharedPreferenceChangeListener styleListener = (prefs, key) -> {
        if (key == null || key.matches("glass|stroke|edgeStrength|joined|rounding|blur|tint|keys|radius|(?:top|body|bottom).*")) {
            handler.removeCallbacks(publishStyle);
            handler.postDelayed(publishStyle, 100);
        }
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> publish();

    @Override public void onCreate() {
        super.onCreate();
        getSharedPreferences(BridgeConfig.FILE, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(listener);
        ModuleConfig.prefs(this).edit().remove("framework").apply();
        ModuleConfig.prefs(this).registerOnSharedPreferenceChangeListener(styleListener);
        XposedServiceHelper.registerListener(this);
    }

    @Override public void onServiceBind(XposedService value) {
        service = value;
        publish();
        publishStyle();
    }

    @Override public void onServiceDied(XposedService value) {
        if (service == value) {
            service = null;
            grantedScope = java.util.Collections.emptySet();
            connected = false;
            ModuleConfig.prefs(this).edit().putString("framework", "LSPosed 已断开").apply();
        }
    }

    // Only appearance values are cached for the first frame. Never publish clipboard,
    // editor or dictionary data to the framework.
    private void publishStyle() {
        XposedService current = service;
        if (current == null) return;
        try {
            SharedPreferences.Editor remote = current.getRemotePreferences("appearance").edit();
            android.os.Bundle style = ModuleConfig.appearance(ModuleConfig.prefs(this));
            for (String key : style.keySet()) {
                Object value = style.get(key);
                if (value instanceof Boolean flag) remote.putBoolean(key, flag);
                if (value instanceof Integer number) remote.putInt(key, number);
            }
            remote.apply();
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Cannot cache initial appearance", e);
        }
    }

    void refreshScope() {
        if (service == null) return;
        try {
            java.util.List<String> scope = service.getScope();
            connected = scope.contains(BridgeConfig.SAMSUNG);
            grantedScope = new java.util.HashSet<>(scope);
        } catch (RuntimeException unavailable) {
            grantedScope = java.util.Collections.emptySet();
        }
    }

    private void publish() {
        XposedService current = service;
        if (current == null) return;
        try {
            SharedPreferences.Editor remote = current.getRemotePreferences(BridgeConfig.FILE).edit();
            getSharedPreferences(BridgeConfig.FILE, MODE_PRIVATE).getAll().forEach((key, value) -> {
                if (value instanceof Boolean flag) remote.putBoolean(key, flag);
                if (value instanceof String text) remote.putString(key, text);
                if (value instanceof Integer number) remote.putInt(key, number);
            });
            remote.apply();
            refreshScope();
            ModuleConfig.prefs(this).edit().putString("framework", current.getFrameworkName()
                    + " · API " + current.getApiVersion() + (connected ? " · 三星键盘已授权" : " · 待授权三星键盘")).apply();
        } catch (RuntimeException e) {
            connected = false;
            Log.w("SamGlass", "Service unavailable", e);
        }
    }
}
