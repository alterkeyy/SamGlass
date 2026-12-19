package io.github.batterSamKeyboard;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.InputMethodInfo;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.robolectric.shadows.ShadowLooper.getShadowMainLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SystemReturnTest {
    private static final String TARGET = "com.tencent.chatterfly.input/.service.AndroidIME";
    private static final String SAMSUNG = BridgeConfig.SAMSUNG + "/.service.HoneyBoardService";
    private SharedPreferences prefs;
    private Operations ops;
    private Controller controller;
    private SystemReturn bridge;

    static class Controller {
        Object mCurToken = new Object();
        String mSelectedMethodId = TARGET, mCurId = TARGET;
        int mImeWindowVis, mCurTokenDisplayId, mDeviceIdToShowIme;
    }

    static class User {
        int mUserId;
        Controller mBindingController = new Controller();
    }

    static class Service {
        int mCurrentImeUserId;
        Handler mHandler = new Handler(Looper.getMainLooper());
        int calls;
        boolean samsungEnabled = true;

        List<InputMethodInfo> getEnabledInputMethodListInternal(int user, int uid) {
            assertEquals(0, user);
            assertEquals(1000, uid);
            return samsungEnabled ? List.of(new InputMethodInfo(BridgeConfig.SAMSUNG,
                    BridgeConfig.SAMSUNG + ".service.HoneyBoardService", "Samsung", null)) : List.of();
        }

        void setInputMethodWithSubtypeIndexLocked(int subtype, int user, String id) {
            assertEquals(-1, subtype);
            assertEquals(0, user);
            assertEquals(SAMSUNG, id);
            calls++;
        }
    }

    static class Operations {
        Service mImms = new Service();
        User mUserData = new User();
        Object mToken = mUserData.mBindingController.mCurToken;

        void setImeWindowStatusAsync(int flags, int disposition) {}
        void setInputMethod(String id, Object future) {}
    }

    @Before public void setup() throws Exception {
        ops = new Operations();
        controller = ops.mUserData.mBindingController;
        prefs = RuntimeEnvironment.getApplication().getSharedPreferences("system", 0);
        prefs.edit().clear().putString(BridgeConfig.TARGET, TARGET)
                .putBoolean(BridgeConfig.ENABLED, true).putBoolean(ReturnSession.ENABLED, true).apply();
        bridge = new SystemReturn(Operations.class, Object.class, new Object(), prefs);
    }

    private void report(int flags) {
        controller.mImeWindowVis = flags;
        bridge.statusChanged(ops, flags);
    }

    private void waitForReturn() {
        getShadowMainLooper().idleFor(Duration.ofMillis(150));
    }

    @Test public void oldReturnPreferenceCannotEnableSystemSwitching() {
        prefs.edit().remove(ReturnSession.ENABLED).putBoolean("autoReturn", true).apply();
        report(3);
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
    }

    @Test public void onlyVisibleToHiddenTransitionSwitchesOnce() {
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
        report(3);
        report(3);
        report(0);
        report(0);
        assertEquals(0, ops.mImms.calls);
        waitForReturn();
        assertEquals(1, ops.mImms.calls);
    }

    @Test public void reopenFlushesPendingReturn() {
        report(3);
        report(0);
        report(3);
        getShadowMainLooper().idle();
        assertEquals(1, ops.mImms.calls);
        waitForReturn();
        assertEquals(1, ops.mImms.calls);
    }

    @Test public void manualChangeOrNewTokenInvalidatesQueuedReturn() {
        report(3);
        report(0);
        controller.mSelectedMethodId = "other/.Ime";
        waitForReturn();
        controller.mSelectedMethodId = TARGET;
        report(3);
        report(0);
        controller.mCurToken = new Object();
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
    }

    @Test public void manualReturnFollowsSelectedServiceAndIgnoresPreviousTarget() {
        String other = "org.fcitx.fcitx5.android.fx/org.fcitx.fcitx5.android.input.FcitxInputMethodService";
        report(3);
        report(0);
        prefs.edit().putString(BridgeConfig.TARGET, other).apply();
        waitForReturn();
        report(3);
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
        controller.mCurToken = ops.mToken = new Object();
        controller.mSelectedMethodId = controller.mCurId = other;
        report(3);
        report(0);
        waitForReturn();
        assertEquals(1, ops.mImms.calls);
    }

    @Test public void legacyOptOutSurvivesUntilNewSettingIsChanged() {
        prefs.edit().putBoolean("alwaysReturnChatterfly", false).apply();
        report(3);
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
        prefs.edit().putBoolean(ReturnSession.EVERY_HIDE, true).apply();
        report(3);
        report(0);
        waitForReturn();
        assertEquals(1, ops.mImms.calls);
    }

    @Test public void onlySamsungRequestsArmOtherTargetsWhenEveryHideIsOff() {
        prefs.edit().putBoolean(ReturnSession.EVERY_HIDE, false).apply();
        String other = "other/.Ime";
        prefs.edit().putString(BridgeConfig.TARGET, other).apply();
        controller.mSelectedMethodId = controller.mCurId = other;
        report(3);
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
        controller.mSelectedMethodId = controller.mCurId = SAMSUNG;
        bridge.requested(ops, other);
        controller.mCurToken = ops.mToken = new Object();
        controller.mSelectedMethodId = controller.mCurId = other;
        report(3);
        report(0);
        waitForReturn();
        assertEquals(1, ops.mImms.calls);
    }

    @Test public void rechecksSettingsAndEnabledListAtExecution() {
        for (String key : List.of(BridgeConfig.ENABLED, ReturnSession.ENABLED, ReturnSession.EVERY_HIDE)) {
            report(3);
            report(0);
            prefs.edit().putBoolean(key, false).apply();
            waitForReturn();
            prefs.edit().putBoolean(key, true).apply();
        }
        report(3);
        report(0);
        ops.mImms.samsungEnabled = false;
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
    }

    @Test public void ignoresBackgroundUsersDisplaysAndDirectSpeech() {
        ops.mUserData.mUserId = 10;
        report(3);
        report(0);
        waitForReturn();
        ops.mUserData.mUserId = 0;
        controller.mCurTokenDisplayId = 2;
        report(3);
        report(0);
        waitForReturn();
        controller.mCurTokenDisplayId = 0;
        prefs.edit().putString(SpeechConfig.MODE, SpeechConfig.SYSTEM).apply();
        report(3);
        report(0);
        waitForReturn();
        assertEquals(0, ops.mImms.calls);
    }

    @Test public void incompatibleFrameworkFailsBeforeInstallingHooks() {
        assertThrows(NoSuchMethodException.class,
                () -> new SystemReturn(Object.class, Object.class, new Object(), prefs));
    }
}
