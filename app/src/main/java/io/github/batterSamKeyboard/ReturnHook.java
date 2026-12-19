package io.github.batterSamKeyboard;

import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

/** Runs only in the target IME, with the user's LSPosed scope grant. */
final class ReturnHook {
    private final SharedPreferences prefs;
    private InputMethodService owner;
    private String source;
    private String target;
    private final PendingReturn pending = new PendingReturn(this::finishReturn);

    ReturnHook(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    static void send(InputMethodService ime, String action, String destination) {
        try {
            ime.getContentResolver().call(DictationProvider.URI, action, destination, null);
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Return handoff unavailable", e);
        }
    }

    void shown(InputMethodService ime) {
        if (owner == ime && source != null) {
            pending.onReopen();
            return;
        }
        clear();
        String configured = prefs.getString(BridgeConfig.TARGET, "");
        if (!ime.getPackageName().equals(BridgeConfig.imePackage(configured))
                || !prefs.getBoolean(ReturnSession.ENABLED, true)) return;
        try {
            Bundle result = ime.getContentResolver().call(DictationProvider.URI, ReturnSession.TAKE, null, null);
            if (result == null) return;
            String samsung = result.getString(ReturnSession.SOURCE);
            if (!BridgeConfig.isSamsungActive(samsung)) return;
            owner = ime;
            source = samsung;
            target = result.getString(BridgeConfig.TARGET);
            Log.i("SamGlass", "IME return armed");
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Return claim unavailable", e);
        }
    }

    boolean back(InputMethodService ime) {
        if (owner != ime || !ime.isInputViewShown() || !prefs.getBoolean(ReturnSession.KEEP_OPEN, true)
                || !canReturn(ime)) return false;
        // Issue the switch from the committed back callback itself. Posting a hide
        // first would collapse the host editor and start a second IME animation.
        return switchBack(ime);
    }

    private boolean canReturn(InputMethodService ime) {
        return source != null && target != null && prefs.getBoolean(ReturnSession.ENABLED, true)
                && prefs.getBoolean(BridgeConfig.ENABLED, true)
                && target.equals(prefs.getString(BridgeConfig.TARGET, ""))
                && target.equals(Settings.Secure.getString(ime.getContentResolver(),
                        Settings.Secure.DEFAULT_INPUT_METHOD));
    }

    void hidden(InputMethodService ime) {
        if (owner != ime || source == null) return;
        pending.schedule(prefs.getInt(ReturnSession.DELAY, ReturnSession.DEFAULT_DELAY));
    }

    static final class PendingReturn {
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Runnable finish;
        private boolean scheduled;

        PendingReturn(Runnable action) {
            finish = () -> {
                scheduled = false;
                action.run();
            };
        }

        void schedule(int delay) {
            if (scheduled) return;
            scheduled = main.postDelayed(finish, ReturnSession.delay(delay));
        }

        void onReopen() {
            if (!scheduled) return;
            main.removeCallbacks(finish);
            finish.run();
        }

        void cancel() {
            main.removeCallbacks(finish);
            scheduled = false;
        }
    }

    void destroyed(InputMethodService ime) {
        if (owner == ime) clear();
    }

    private void finishReturn() {
        InputMethodService ime = owner;
        if (ime == null) return;
        if (canReturn(ime)) switchBack(ime);
        else clear();
    }

    private boolean switchBack(InputMethodService ime) {
        try {
            for (InputMethodInfo info : ime.getSystemService(InputMethodManager.class).getEnabledInputMethodList()) {
                if (!source.equals(info.getId())) continue;
                String destination = source;
                clear();
                ime.switchInputMethod(destination);
                Log.i("SamGlass", "Return requested for Samsung");
                return true;
            }
        } catch (RuntimeException e) {
            Log.w("SamGlass", "Unable to restore Samsung", e);
        }
        clear();
        return false;
    }

    private void clear() {
        pending.cancel();
        owner = null;
        source = null;
        target = null;
    }
}
