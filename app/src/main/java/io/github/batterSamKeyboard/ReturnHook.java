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
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences prefs;
    private InputMethodService owner;
    private String source;
    private String target;
    private final Runnable finish = this::finishReturn;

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
        main.removeCallbacks(finish);
        if (owner == ime && source != null) return;
        clear();
        try {
            Bundle result = ime.getContentResolver().call(DictationProvider.URI, ReturnSession.TAKE, null, null);
            if (result == null) return;
            String samsung = result.getString(ReturnSession.SOURCE);
            if (!BridgeConfig.isSamsungActive(samsung)) return;
            owner = ime;
            source = samsung;
            target = result.getString(BridgeConfig.TARGET);
            Log.i("SamGlass", "Chatterfly return armed");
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
                && prefs.getBoolean(BridgeConfig.ENABLED, false)
                && target.equals(prefs.getString(BridgeConfig.TARGET, ""))
                && target.equals(Settings.Secure.getString(ime.getContentResolver(),
                        Settings.Secure.DEFAULT_INPUT_METHOD));
    }

    void hidden(InputMethodService ime) {
        if (owner != ime || source == null) return;
        main.removeCallbacks(finish);
        main.postDelayed(finish, ReturnSession.delay(prefs.getInt(ReturnSession.DELAY, ReturnSession.DEFAULT_DELAY)));
    }

    void destroyed(InputMethodService ime) {
        if (owner == ime) clear();
    }

    private void finishReturn() {
        InputMethodService ime = owner;
        if (ime == null) return;
        if (!ime.isInputViewShown() && canReturn(ime)) switchBack(ime);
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
        main.removeCallbacks(finish);
        owner = null;
        source = null;
        target = null;
    }
}
