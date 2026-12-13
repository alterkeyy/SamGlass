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

    private static final ReturnSession RETURN = new ReturnSession();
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
        if (BridgeConfig.SAMSUNG.equals(caller)) {
            if (SpeechConfig.START.equals(method) || SpeechConfig.CANCEL.equals(method)) {
                return CloudSpeech.handle(context, method, editor, extras);
            }
            if ("config".equals(method)) {
                Bundle config = ModuleConfig.read(context);
                PreviewRequest.fill(config);
                return config;
            }
            if ("previewResult".equals(method) && extras != null) {
                PreviewRequest.accept(editor, extras.getString("words"));
                return result;
            }
            if ("report".equals(method) && extras != null) {
                if (extras.containsKey(SamsungPages.TOKEN)) {
                    SamsungPages.receive(extras.getParcelable(SamsungPages.TOKEN));
                }
                SharedPreferences.Editor update = ModuleConfig.prefs(context).edit();
                if (extras.containsKey("voiceSpace")) update.putBoolean("voiceSpace", extras.getBoolean("voiceSpace"));
                if (extras.containsKey("reply")) update.putLong("reply", extras.getLong("reply"));
                for (String key : new String[]{"effectStatus", "dictStatus", "system", "original", "missing", "empty", "learned"}) {
                    if (extras.containsKey(key)) update.putString(key, extras.getString(key));
                }
                update.apply();
                return result;
            }
        }
        SharedPreferences config = context.getSharedPreferences(BridgeConfig.FILE, Context.MODE_PRIVATE);
        String target = config.getString(BridgeConfig.TARGET, "");
        String targetPackage = BridgeConfig.imePackage(target);
        if (ReturnSession.DROP.equals(method) && BridgeConfig.SAMSUNG.equals(caller)) {
            RETURN.clear();
            return result;
        }
        if (ReturnSession.BEGIN.equals(method) || ReturnSession.TAKE.equals(method)) {
            if (!config.getBoolean(ReturnSession.ENABLED, true) || !config.getBoolean(BridgeConfig.ENABLED, false)
                    || !ReturnSession.supported(target)) return result;
            String active = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            long now = SystemClock.elapsedRealtime();
            if (ReturnSession.BEGIN.equals(method) && BridgeConfig.SAMSUNG.equals(caller) && target.equals(editor)) {
                RETURN.begin(active, target, now);
            } else if (ReturnSession.TAKE.equals(method) && targetPackage.equals(caller)) {
                result.putString(ReturnSession.SOURCE, RETURN.take(active, target, now));
                result.putString(BridgeConfig.TARGET, target);
            }
            return result;
        }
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

    @Override
    public android.os.ParcelFileDescriptor openFile(Uri uri, String mode) throws java.io.FileNotFoundException {
        if (!BridgeConfig.SAMSUNG.equals(getCallingPackage()) || !"r".equals(mode)
                || uri.getPath() == null || !uri.getPath().matches("/9[0-9]{4}[.]scel")) {
            throw new java.io.FileNotFoundException();
        }
        return android.os.ParcelFileDescriptor.open(new java.io.File(getContext().getFilesDir(),
                uri.getLastPathSegment()), android.os.ParcelFileDescriptor.MODE_READ_ONLY);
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
