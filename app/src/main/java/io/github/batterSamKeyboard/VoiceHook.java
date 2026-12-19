package io.github.batterSamKeyboard;

import android.inputmethodservice.InputMethodService;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import java.lang.ref.WeakReference;

import android.content.SharedPreferences;
import android.widget.PopupWindow;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;

public final class VoiceHook extends XposedModule {
    private WeakReference<InputMethodService> service = new WeakReference<>(null);
    private SharedPreferences preferences;
    private HoneyRuntime runtime;
    private boolean spaceInstalled;
    private DirectSpeech speech;

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage()) return;
        String pkg = param.getPackageName();
        if (!BridgeConfig.SAMSUNG.equals(pkg)) return;
        preferences = getRemotePreferences(BridgeConfig.FILE);
        try {
            hook(InputMethodService.class.getDeclaredMethod("onCreate")).intercept(chain -> {
                Object result = chain.proceed();
                InputMethodService ime = (InputMethodService) chain.getThisObject();
                service = new WeakReference<>(ime);
                if (runtime != null) runtime.close();
                if (!spaceInstalled) hookVoiceSpace(ime, ime.getClass().getClassLoader());
                runtime = new HoneyRuntime(ime, spaceInstalled);
                try {
                    runtime.prime(getRemotePreferences("appearance"));
                } catch (RuntimeException ignored) {
                    // The provider refresh still runs without the optional startup cache.
                }
                log("Samsung input method created");
                return result;
            });
            hook(InputMethodService.class.getDeclaredMethod("onDestroy")).intercept(chain -> {
                cancelSpeech();
                if (runtime != null && service.get() == chain.getThisObject()) {
                    runtime.close();
                    runtime = null;
                    service.clear();
                }
                return chain.proceed();
            });
            for (String method : new String[]{"performClick", "callOnClick"}) {
                hook(View.class.getDeclaredMethod(method)).intercept(chain -> {
                    InputMethodService current = service.get();
                    View view = (View) chain.getThisObject();
                    if (current != null && current.isInputViewShown() && view.isEnabled()
                            && view.isAttachedToWindow() && switchForClick(current, view)) return true;
                    return chain.proceed();
                });
            }
            for (Method method : PopupWindow.class.getDeclaredMethods()) {
                if (!method.getName().equals("showAtLocation") && !method.getName().equals("showAsDropDown")) continue;
                hook(method).intercept(chain -> {
                    Object result = chain.proceed();
                    if (runtime != null) runtime.popup((PopupWindow) chain.getThisObject());
                    return result;
                });
            }
            hook(InputMethodService.class.getDeclaredMethod("onWindowHidden")).intercept(chain -> {
                cancelSpeech();
                return chain.proceed();
            });
            hook(InputMethodService.class.getDeclaredMethod("onFinishInput")).intercept(chain -> {
                cancelSpeech();
                return chain.proceed();
            });
            Class<?> honey = Class.forName(pkg + ".service.HoneyBoardService", false, param.getClassLoader());
            hook(honey.getDeclaredMethod("onStartInputView", EditorInfo.class, boolean.class)).intercept(chain -> {
                Object result = chain.proceed();
                cancelSpeech();
                if (runtime != null) runtime.onInput();
                return result;
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            android.util.Log.w("SamGlass", "Hook unavailable", e);
        }
    }

    @Override public void onSystemServerStarting(SystemServerStartingParam param) {
        try {
            SystemReturn bridge = new SystemReturn(param.getClassLoader(),
                    getRemotePreferences(BridgeConfig.FILE));
            hook(bridge.status).intercept(chain -> {
                Object result = chain.proceed();
                bridge.statusChanged(chain.getThisObject(), (int) chain.getArgs().get(0));
                return result;
            });
            hook(bridge.switchIme).intercept(chain -> {
                bridge.requested(chain.getThisObject(), (String) chain.getArgs().get(0));
                return chain.proceed();
            });
            log("System IME return hooks installed");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            android.util.Log.w("SamGlass", "System IME return unavailable", e);
        }
    }

    // Only intercept the voice branch of Samsung's long-press dispatcher. Normal
    // spaces and cursor-control gestures never pass through this method.
    private void hookVoiceSpace(InputMethodService ime, ClassLoader loader) {
        try {
            long build = ime.getPackageManager().getPackageInfo(BridgeConfig.SAMSUNG, 0).getLongVersionCode();
            String owner = switch ((int) build) {
                case 593103400 -> "r90.o1";
                case 593088400 -> "na0.o1";
                default -> null;
            };
            if (owner == null) return;
            Method voice = Class.forName(owner, false, loader).getDeclaredMethod("l");
            if (voice.getReturnType() != void.class) return;
            hook(voice).intercept(chain -> {
                InputMethodService current = service.get();
                if (current != null && current.isInputViewShown()
                        && preferences.getString(BridgeConfig.SELECTOR, "").isEmpty()
                        && route(current)) return null;
                return chain.proceed();
            });
            spaceInstalled = true;
            log("Voice space shortcut ready");
        } catch (Exception | LinkageError e) {
            android.util.Log.w("SamGlass", "Voice space shortcut unavailable", e);
        }
    }

    private boolean switchForClick(InputMethodService current, View view) {
        String resource = resourceName(view);
        if (preferences.getBoolean(BridgeConfig.DIAGNOSTICS, false) && resource.startsWith(BridgeConfig.SAMSUNG + ":")) {
            log("Click resource " + resource);
        }
        String selector = preferences.getString(BridgeConfig.SELECTOR, "");
        if (selector.isEmpty()) {
            String label = "";
            if (resource.equals(BridgeConfig.SAMSUNG + ":id/bee_image_view_frame")) {
                int id = view.getResources().getIdentifier("toolbar_voice_input", "string", BridgeConfig.SAMSUNG);
                if (id != 0) label = view.getResources().getString(id);
            }
            if (!BridgeConfig.isVoiceButton(resource, view.getContentDescription(), label)) return false;
        } else if (!BridgeConfig.validSelector(selector)
                || !BridgeConfig.matches(selector, resource, view.getContentDescription())) {
            return false;
        }
        return route(current);
    }

    private void cancelSpeech() {
        if (speech != null) speech.cancel();
        speech = null;
    }

    private boolean route(InputMethodService current) {
        String target = preferences.getString(BridgeConfig.TARGET, "");
        boolean enabled = preferences.getBoolean(BridgeConfig.ENABLED, true);
        if (!enabled) return false;
        String active = Settings.Secure.getString(current.getContentResolver(),
                Settings.Secure.DEFAULT_INPUT_METHOD);
        if (!BridgeConfig.isSamsungActive(active)) {
            return false;
        }
        if (!SpeechConfig.IME.equals(preferences.getString(SpeechConfig.MODE, SpeechConfig.IME))) {
            if (speech != null && speech.active()) cancelSpeech();
            else {
                speech = new DirectSpeech(current, preferences);
                speech.start();
            }
            return true;
        }
        if (!BridgeConfig.canRoute(enabled, target)) return false;
        InputMethodManager manager = current.getSystemService(InputMethodManager.class);
        if (BridgeConfig.PICKER.equals(target)) {
            manager.showInputMethodPicker();
            log("Opened the system IME picker");
            return true;
        }
        for (InputMethodInfo info : manager.getEnabledInputMethodList()) {
            if (target.equals(info.getId()) && !BridgeConfig.SAMSUNG.equals(info.getPackageName())) {
                current.switchInputMethod(target);
                log("Switch requested for " + target);
                return true;
            }
        }
        log("Selected input method is no longer enabled");
        return false;
    }

    static String resourceName(View view) {
        if (view.getId() != View.NO_ID) {
            try {
                return view.getResources().getResourceName(view.getId());
            } catch (android.content.res.Resources.NotFoundException ignored) {
                // A view can have a programmatically generated ID.
            }
        }
        return "";
    }

    private static void log(String message) {
        android.util.Log.i("SamGlass", message);
    }
}
