package io.github.batterSamKeyboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

public final class DictationProvider extends ContentProvider {
    static final Uri URI = Uri.parse("content://io.github.batterSamKeyboard.dictation");
    static final String ARM = "arm";
    static final String CONSUME = "consume";
    static final String CANCEL = "cancel";
    static final String OK = "ok";

    private static final DictationSession SESSION = new DictationSession();
    // SettingsActivity and this provider run in the same app process.
    private static String currentPreview;

    static synchronized void setPreviewEditor(String key) {
        currentPreview = key;
        SESSION.clear();
    }

    static synchronized void cancelPending() {
        SESSION.clear();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String editor, Bundle extras) {
        Bundle result = new Bundle();
        Context context = getContext();
        String caller = getCallingPackage(); // Checked against the caller UID by ContentProvider.
        if (context == null || caller == null) {
            return result;
        }
        SharedPreferences config = context.getSharedPreferences(BridgeConfig.FILE, Context.MODE_PRIVATE);
        String target = config.getString(BridgeConfig.TARGET, "");
        String targetPackage = BridgeConfig.imePackage(target);
        synchronized (DictationProvider.class) {
            if (CANCEL.equals(method) && BridgeConfig.SAMSUNG.equals(caller)) {
                SESSION.clear();
                return result;
            }
            if (currentPreview == null || !currentPreview.equals(editor)
                    || !BridgeConfig.canAutoStart(config.getBoolean(BridgeConfig.ENABLED, true),
                        config.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false), target,
                        config.getString(BridgeConfig.TARGET_MIC, ""))) {
                return result;
            }
            String active = Settings.Secure.getString(context.getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            long now = SystemClock.elapsedRealtime();
            if (ARM.equals(method) && BridgeConfig.SAMSUNG.equals(caller)
                    && BridgeConfig.isSamsungActive(active)) {
                SESSION.arm(target, editor, now);
                result.putBoolean(OK, true);
            } else if (CONSUME.equals(method) && targetPackage.equals(caller) && target.equals(active)) {
                result.putBoolean(OK, SESSION.consume(active, editor, now));
            }
        }
        return result;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        throw new UnsupportedOperationException();
    }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
