package io.github.batterSamKeyboard;


import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.shadows.ShadowLooper.getShadowMainLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReturnHookTest {
    public static class FakeIme extends android.inputmethodservice.InputMethodService {
        String requested;

        @Override public String getPackageName() { return ReturnSession.CHATTERFLY; }
        @Override public void switchInputMethod(String id) { requested = id; }
    }

    @Test public void hideRequestsSamsungWithoutProviderOrHandoff() {
        var controller = org.robolectric.Robolectric.buildService(FakeIme.class);
        FakeIme ime = controller.get();
        String target = ReturnSession.CHATTERFLY + "/.service.AndroidIME";
        var prefs = ime.getSharedPreferences("localReturn", 0);
        prefs.edit().putString(BridgeConfig.TARGET, target).putBoolean(BridgeConfig.ENABLED, true).apply();
        android.provider.Settings.Secure.putString(ime.getContentResolver(),
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD, target);
        var samsung = new android.view.inputmethod.InputMethodInfo(BridgeConfig.SAMSUNG,
                BridgeConfig.SAMSUNG + ".service.HoneyBoardService", "Samsung", null);
        org.robolectric.shadows.ShadowInputMethodManager manager = org.robolectric.shadow.api.Shadow.extract(
                ime.getSystemService(android.view.inputmethod.InputMethodManager.class));
        manager.setEnabledInputMethodInfoList(java.util.List.of(samsung));
        ReturnHook hook = new ReturnHook(prefs);
        hook.shown(ime);
        hook.hidden(ime);
        getShadowMainLooper().idleFor(Duration.ofMillis(150));
        assertEquals(samsung.getId(), ime.requested);
    }

    @Test public void chatterflyCanRestoreWithoutProviderOnlyWhileSelectedAndEnabled() {
        String pkg = ReturnSession.CHATTERFLY;
        String active = pkg + "/.service.AndroidIME";
        var prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("restore", 0);
        prefs.edit().putString(BridgeConfig.TARGET, active).putBoolean(BridgeConfig.ENABLED, true).apply();
        assertTrue(ReturnHook.restoreOnHide(prefs, pkg, active));
        assertFalse(ReturnHook.restoreOnHide(prefs, pkg, null));
        assertFalse(ReturnHook.restoreOnHide(prefs, pkg, "other/.Ime"));
        assertFalse(ReturnHook.restoreOnHide(prefs, "other", active));
        assertFalse(ReturnHook.restoreOnHide(prefs, pkg, pkg + "/.OtherService"));
        for (String key : new String[]{ReturnSession.ALWAYS_CHATTERFLY, ReturnSession.ENABLED, BridgeConfig.ENABLED}) {
            prefs.edit().putBoolean(key, false).apply();
            assertFalse(ReturnHook.restoreOnHide(prefs, pkg, active));
            prefs.edit().putBoolean(key, true).apply();
        }
        prefs.edit().putString(SpeechConfig.MODE, SpeechConfig.SYSTEM).apply();
        assertFalse(ReturnHook.restoreOnHide(prefs, pkg, active));
    }

    @Test public void rapidReopenReturnsOnceWithoutWaitingForDelay() {
        int[] calls = {0};
        ReturnHook.PendingReturn pending = new ReturnHook.PendingReturn(() -> calls[0]++);
        pending.onReopen();
        pending.schedule(150);
        pending.schedule(150);
        assertEquals(0, calls[0]);
        pending.onReopen();
        assertEquals(1, calls[0]);
        getShadowMainLooper().idleFor(Duration.ofSeconds(1));
        assertEquals(1, calls[0]);
    }

    @Test public void normalHideReturnsUnlessCancelled() {
        int[] calls = {0};
        ReturnHook.PendingReturn pending = new ReturnHook.PendingReturn(() -> calls[0]++);
        pending.schedule(150);
        getShadowMainLooper().idleFor(Duration.ofMillis(150));
        assertEquals(1, calls[0]);
        pending.schedule(150);
        pending.cancel();
        pending.onReopen();
        getShadowMainLooper().idleFor(Duration.ofSeconds(1));
        assertEquals(1, calls[0]);
    }
}
