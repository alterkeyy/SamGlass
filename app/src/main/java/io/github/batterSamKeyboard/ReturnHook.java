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

    // A keyboard can override the IME callbacks or hide its own window.
    @androidx.annotation.RequiresApi(34)
    void observeWindow(InputMethodService ime) {
        android.view.View decor = ime.getWindow().getWindow().getDecorView();
        decor.getViewTreeObserver().addOnWindowVisibilityChangeListener(visibility -> {
            if (visibility == android.view.View.VISIBLE) shown(ime);
            else hidden(ime);
        });
        Log.i("SamGlass", "Chatterfly window observer installed");
    }

    void shown(InputMethodService ime) {
        if (owner == ime) {
            pending.onReopen();
            return;
        }
        clear();
        String configured = prefs.getString(BridgeConfig.TARGET, "");
        if (!ime.getPackageName().equals(BridgeConfig.imePackage(configured))
                || !prefs.getBoolean(ReturnSession.ENABLED, true)) return;
        if (restoreOnHide(prefs, ime.getPackageName(), configured)) {
            owner = ime;
            target = configured;
            Log.i("SamGlass", "Chatterfly return armed locally");
            return;
        }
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
        String active = activeIme(ime);
        if (target == null || !target.equals(active)) return false;
        if (source == null) return restoreOnHide(prefs, ime.getPackageName(), active);
        return prefs.getBoolean(ReturnSession.ENABLED, true)
                && prefs.getBoolean(BridgeConfig.ENABLED, true)
                && SpeechConfig.IME.equals(prefs.getString(SpeechConfig.MODE, SpeechConfig.IME))
                && target.equals(prefs.getString(BridgeConfig.TARGET, ""));
    }

    static boolean restoreOnHide(SharedPreferences prefs, String pkg, String active) {
        return ReturnSession.CHATTERFLY.equals(pkg)
                && active != null && pkg.equals(BridgeConfig.imePackage(active))
                && active.equals(prefs.getString(BridgeConfig.TARGET, ""))
                && prefs.getBoolean(BridgeConfig.ENABLED, true)
                && prefs.getBoolean(ReturnSession.ENABLED, true)
                && prefs.getBoolean(ReturnSession.ALWAYS_CHATTERFLY, true)
                && SpeechConfig.IME.equals(prefs.getString(SpeechConfig.MODE, SpeechConfig.IME));
    }

    private static String activeIme(InputMethodService ime) {
        return Settings.Secure.getString(ime.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    }

    void hidden(InputMethodService ime) {
        if (owner != ime) return;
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
        else {
            Log.i("SamGlass", "Return skipped: keyboard or settings changed");
            clear();
        }
    }

    private boolean switchBack(InputMethodService ime) {
        try {
            for (InputMethodInfo info : ime.getSystemService(InputMethodManager.class).getEnabledInputMethodList()) {
                String destination = info.getId();
                if (!BridgeConfig.isSamsungActive(destination)) continue;
                if (source != null && !source.equals(destination)) continue;
                clear();
                ime.switchInputMethod(destination);
                Log.i("SamGlass", "Return requested for Samsung");
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (destination.equals(activeIme(ime))) Log.i("SamGlass", "Samsung return confirmed");
                    else Log.w("SamGlass", "Samsung not active after return request");
                }, 500);
                return true;
            }
            Log.w("SamGlass", "Samsung missing from enabled keyboards");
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
