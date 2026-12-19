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
        preferences = getRemotePreferences(BridgeConfig.FILE);
        try {
            if (!BridgeConfig.SAMSUNG.equals(pkg)) {
                installReturn();
                hook(InputMethodService.class.getDeclaredMethod("onStartInputView",
                        EditorInfo.class, boolean.class)).intercept(chain -> {
                    Object result = chain.proceed();
                    String target = preferences.getString(BridgeConfig.TARGET, "");
                    String mic = preferences.getString(BridgeConfig.TARGET_MIC, "");
                    if (SpeechConfig.IME.equals(preferences.getString(SpeechConfig.MODE, SpeechConfig.IME))
                            && pkg.equals(BridgeConfig.imePackage(target))
                            && BridgeConfig.canAutoStart(preferences.getBoolean(BridgeConfig.ENABLED, true),
                            preferences.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false), target, mic)) {
                        TargetDictation.startWhenReady((InputMethodService) chain.getThisObject(),
                                mic, (EditorInfo) chain.getArgs().get(0));
                    }
                    return result;
                });
                return;
            }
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

    private void installReturn() throws NoSuchMethodException {
        ReturnHook back = new ReturnHook(preferences);
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            hook(InputMethodService.class.getDeclaredMethod("onCreate")).intercept(chain -> {
                Object result = chain.proceed();
                InputMethodService ime = (InputMethodService) chain.getThisObject();
                if (ReturnSession.CHATTERFLY.equals(ime.getPackageName())) back.observeWindow(ime);
                return result;
            });
        }
        // Some keyboards override the window callbacks without calling super.
        for (Method method : new Method[]{
                InputMethodService.class.getDeclaredMethod("onWindowShown"),
                InputMethodService.class.getDeclaredMethod("showWindow", boolean.class)}) {
            hook(method).intercept(chain -> {
                Object result = chain.proceed();
                InputMethodService ime = (InputMethodService) chain.getThisObject();
                if (method.getParameterCount() == 0 || ime.isInputViewShown()) back.shown(ime);
                return result;
            });
        }
        for (String name : new String[]{"onWindowHidden", "hideWindow"}) {
            hook(InputMethodService.class.getDeclaredMethod(name)).intercept(chain -> {
                Object result = chain.proceed();
                back.hidden((InputMethodService) chain.getThisObject());
                return result;
            });
        }
        hook(InputMethodService.class.getDeclaredMethod("onDestroy")).intercept(chain -> {
            back.destroyed((InputMethodService) chain.getThisObject());
            return chain.proceed();
        });
        installCommittedBack(back);
        log("IME return hook ready");
    }

    // LSPosed exposes this optional framework hook in the target process. On One UI
    // both the committed back gesture and key event reach it. Keep a public key
    // callback fallback for runtimes where the internal method cannot be hooked.
    @android.annotation.SuppressLint("SoonBlockedPrivateApi")
    private void installCommittedBack(ReturnHook back) throws NoSuchMethodException {
        try {
            Method method = InputMethodService.class.getDeclaredMethod("handleBack", boolean.class);
            hook(method).intercept(chain -> {
                if (Boolean.TRUE.equals(chain.getArgs().get(0)) && back.back((InputMethodService) chain.getThisObject())) {
                    return true;
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            log("Using public back-key callback");
            hook(InputMethodService.class.getMethod("onKeyUp", int.class, android.view.KeyEvent.class))
                    .intercept(chain -> {
                        android.view.KeyEvent event = (android.view.KeyEvent) chain.getArgs().get(1);
                        if (event.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK
                                && event.isTracking() && !event.isCanceled()
                                && back.back((InputMethodService) chain.getThisObject())) return true;
                        return chain.proceed();
                    });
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
        String resource = TargetDictation.resourceName(view);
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
                boolean autoStart = BridgeConfig.canAutoStart(true,
                        preferences.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false), target,
                        preferences.getString(BridgeConfig.TARGET_MIC, ""));
                if (autoStart) {
                    TargetDictation.cancel(current);
                    TargetDictation.arm(current);
                }
                boolean returning = ReturnSession.supported(target)
                        && preferences.getBoolean(ReturnSession.ENABLED, true)
                        && !ReturnHook.restoreOnHide(preferences, info.getPackageName(), target);
                if (returning) ReturnHook.send(current, ReturnSession.BEGIN, target);
                try {
                    current.switchInputMethod(target);
                } catch (RuntimeException failure) {
                    if (returning) ReturnHook.send(current, ReturnSession.DROP, target);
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
        android.util.Log.i("SamGlass", message);
    }
}
