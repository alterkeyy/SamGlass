package io.github.voicebridge;

import android.content.res.Resources;
import android.inputmethodservice.InputMethodService;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.lang.ref.WeakReference;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class VoiceHook implements IXposedHookLoadPackage {
    private static final String SAMSUNG = "com.samsung.android.honeyboard";
    private static final String MODULE = "io.github.voicebridge";
    private WeakReference<InputMethodService> service = new WeakReference<>(null);
    private XSharedPreferences preferences;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam loaded) {
        if (!SAMSUNG.equals(loaded.packageName)) {
            return;
        }
        preferences = new XSharedPreferences(MODULE, "bridge");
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

    private boolean switchForClick(InputMethodService current, View view) {
        preferences.reload();
        String resource = resourceName(view);
        if (preferences.getBoolean("diagnostics", false) && resource.startsWith(SAMSUNG + ":")) {
            log("Click resource " + resource);
        }
        String selector = preferences.getString("selector", "");
        String target = preferences.getString("target", "");
        if (selector.isEmpty() || target.isEmpty() ||
                !(selector.equals(resource) || TextUtils.equals(selector, view.getContentDescription()))) {
            return false;
        }

        String active = Settings.Secure.getString(current.getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        if (active == null || !active.startsWith(SAMSUNG + "/")) {
            return false;
        }
        InputMethodManager manager = current.getSystemService(InputMethodManager.class);
        for (InputMethodInfo info : manager.getEnabledInputMethodList()) {
            if (target.equals(info.getId()) && !SAMSUNG.equals(info.getPackageName())) {
                current.switchInputMethod(target);
                log("Switch requested for " + target);
                return true;
            }
        }
        log("Selected input method is no longer enabled");
        return false;
    }

    private static String resourceName(View view) {
        if (view.getId() != View.NO_ID) {
            try {
                return view.getResources().getResourceName(view.getId());
            } catch (Resources.NotFoundException ignored) {
                // Views can have IDs assigned at runtime.
            }
        }
        return "";
    }

    private static void log(String message) {
        XposedBridge.log("VoiceBridge: " + message);
    }
}
