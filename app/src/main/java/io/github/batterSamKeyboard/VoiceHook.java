package io.github.batterSamKeyboard;

import android.inputmethodservice.InputMethodService;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import java.lang.ref.WeakReference;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class VoiceHook implements IXposedHookLoadPackage {
    private static final String MODULE = "io.github.batterSamKeyboard";
    private WeakReference<InputMethodService> service = new WeakReference<>(null);
    private XSharedPreferences preferences;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam loaded) {
        if (!loaded.isFirstApplication) {
            return;
        }
        preferences = new XSharedPreferences(MODULE, BridgeConfig.FILE);
        if (!BridgeConfig.SAMSUNG.equals(loaded.packageName)) {
            installTargetHook(loaded.packageName);
            return;
        }
        XposedHelpers.findAndHookMethod(InputMethodService.class, "onCreate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                service = new WeakReference<>((InputMethodService) param.thisObject);
                log("Samsung input method created");
            }
        });

        XC_MethodHook click = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                InputMethodService current = service.get();
                View view = (View) param.thisObject;
                if (current == null || !current.isInputViewShown() ||
                        !view.isEnabled() || !view.isAttachedToWindow()) {
                    return;
                }
                try {
                    if (switchForClick(current, view)) {
                        param.setResult(true);
                    }
                } catch (RuntimeException error) {
                    log("Switch failed: " + error.getClass().getSimpleName());
                }
            }
        };
        XposedHelpers.findAndHookMethod(View.class, "performClick", click);
        XposedHelpers.findAndHookMethod(View.class, "callOnClick", click);
    }

    private void installTargetHook(String packageName) {
        XposedHelpers.findAndHookMethod(InputMethodService.class, "onStartInputView",
                EditorInfo.class, boolean.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                preferences.reload();
                String target = preferences.getString(BridgeConfig.TARGET, "");
                String mic = preferences.getString(BridgeConfig.TARGET_MIC, "");
                if (packageName.equals(BridgeConfig.imePackage(target))
                        && BridgeConfig.canAutoStart(preferences.getBoolean(BridgeConfig.ENABLED, true),
                            preferences.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false), target, mic)) {
                    TargetDictation.startWhenReady((InputMethodService) param.thisObject,
                            mic, (EditorInfo) param.args[0]);
                }
            }
        });
    }

    private boolean switchForClick(InputMethodService current, View view) {
        preferences.reload();
        String resource = TargetDictation.resourceName(view);
        if (preferences.getBoolean(BridgeConfig.DIAGNOSTICS, false) && resource.startsWith(BridgeConfig.SAMSUNG + ":")) {
            log("Click resource " + resource);
        }
        String selector = preferences.getString(BridgeConfig.SELECTOR, "");
        String target = preferences.getString(BridgeConfig.TARGET, "");
        if (!BridgeConfig.canAttempt(preferences.getBoolean(BridgeConfig.ENABLED, true), target, selector)
                || !BridgeConfig.matches(selector, resource, view.getContentDescription())) {
            return false;
        }

        String active = Settings.Secure.getString(current.getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        if (!BridgeConfig.isSamsungActive(active)) {
            return false;
        }
        InputMethodManager manager = current.getSystemService(InputMethodManager.class);
        if (BridgeConfig.PICKER.equals(target)) {
            manager.showInputMethodPicker();
            log("Opened the system IME picker");
            return true;
        }
        for (InputMethodInfo info : manager.getEnabledInputMethodList()) {
            if (target.equals(info.getId()) && !BridgeConfig.SAMSUNG.equals(info.getPackageName())) {
                boolean autoStart = BridgeConfig.canAutoStart(true,
                        preferences.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false), target,
                        preferences.getString(BridgeConfig.TARGET_MIC, ""));
                if (autoStart) {
                    TargetDictation.cancel(current);
                    TargetDictation.arm(current);
                }
                try {
                    current.switchInputMethod(target);
                } catch (RuntimeException failure) {
                    if (autoStart) TargetDictation.cancel(current);
                    throw failure;
                }
                log("Switch requested for " + target);
                return true;
            }
        }
        log("Selected input method is no longer enabled");
        return false;
    }

    private static void log(String message) {
        XposedBridge.log("SamGlass: " + message);
    }
}
