package io.github.batterSamKeyboard;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.inputmethod.InputMethodInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** Android 16 One UI IMMS adapter. No editor, text or microphone access. */
final class SystemReturn {
    private static final String IMMS = "com.android.server.inputmethod.InputMethodManagerService";
    private static final int IME_VISIBLE = 2;
    private static final String TAG = "SamGlass";
    final Method status, switchIme;
    private final Method enabled, select;
    private final Field service, user, token, handler, currentUser, userId, binding;
    private final Field selected, current, currentToken, visibility, display, device;
    private final Object lock;
    private final SharedPreferences prefs;
    private final ReturnSession handoff = new ReturnSession();

    // Access only under ImfLock. A new binding invalidates the previous window.
    private Object visibleToken;
    private String source;
    private Runnable pending;
    private long generation;
    private volatile boolean failed;

    SystemReturn(ClassLoader loader, SharedPreferences prefs) throws ReflectiveOperationException {
        this(Class.forName(IMMS + "$InputMethodPrivilegedOperationsImpl", false, loader),
                Class.forName("com.android.internal.infra.AndroidFuture", false, loader),
                Class.forName("com.android.server.inputmethod.ImfLock", false, loader), prefs);
    }

    SystemReturn(Class<?> ops, Class<?> future, Object lock, SharedPreferences prefs)
            throws ReflectiveOperationException {
        this.lock = lock;
        this.prefs = prefs;
        status = ops.getDeclaredMethod("setImeWindowStatusAsync", int.class, int.class);
        switchIme = ops.getDeclaredMethod("setInputMethod", String.class, future);
        service = field(ops, "mImms");
        token = field(ops, "mToken");
        user = field(ops, "mUserData");
        userId = field(user.getType(), "mUserId");
        binding = field(user.getType(), "mBindingController");
        Class<?> controller = binding.getType();
        currentToken = field(controller, "mCurToken");
        selected = field(controller, "mSelectedMethodId");
        current = field(controller, "mCurId");
        visibility = field(controller, "mImeWindowVis");
        display = field(controller, "mCurTokenDisplayId");
        device = field(controller, "mDeviceIdToShowIme");
        Class<?> imms = service.getType();
        handler = field(imms, "mHandler");
        currentUser = field(imms, "mCurrentImeUserId");
        enabled = imms.getDeclaredMethod("getEnabledInputMethodListInternal", int.class, int.class);
        select = imms.getDeclaredMethod("setInputMethodWithSubtypeIndexLocked", int.class, int.class, String.class);
        enabled.setAccessible(true);
        select.setAccessible(true);
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private String configured() {
        if (!prefs.getBoolean(BridgeConfig.ENABLED, false)
                || !prefs.getBoolean(ReturnSession.ENABLED, false)
                || !SpeechConfig.IME.equals(prefs.getString(SpeechConfig.MODE, SpeechConfig.IME))) return null;
        String target = prefs.getString(BridgeConfig.TARGET, "");
        return ReturnSession.supported(target) ? target : null;
    }

    // Only owner user, default display and a live, currently selected IME.
    private Object controller(Object ops) throws IllegalAccessException {
        Object data = user.get(ops);
        if (userId.getInt(data) != 0 || currentUser.getInt(service.get(ops)) != 0) return null;
        Object value = binding.get(data);
        if (token.get(ops) == null || token.get(ops) != currentToken.get(value)
                || display.getInt(value) != 0 || device.getInt(value) != 0) return null;
        String id = (String) current.get(value);
        return id != null && id.equals(selected.get(value)) ? value : null;
    }

    void requested(Object ops, String destination) {
        if (failed || destination == null) return;
        try {
            if (!destination.equals(configured())) return;
            synchronized (lock) {
                Object value = controller(ops);
                if (value != null) handoff.begin((String) current.get(value), destination, SystemClock.elapsedRealtime());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    // Called after the framework has validated the token and applied visibility.
    void statusChanged(Object ops, int flags) {
        if (failed) return;
        try {
            String target = configured();
            boolean always = target != null && ReturnSession.everyHide(prefs);
            int delay = target == null ? 0 : prefs.getInt(ReturnSession.DELAY, ReturnSession.DEFAULT_DELAY);
            synchronized (lock) {
                if (target == null) {
                    reset();
                    handoff.clear();
                    return;
                }
                Object value = controller(ops);
                if (value == null || visibility.getInt(value) != flags) return;
                Object key = token.get(ops);
                if (!target.equals(current.get(value))) {
                    reset();
                    return;
                }
                Handler queue = (Handler) handler.get(service.get(ops));
                if (visibleToken != key) reset();
                if ((flags & IME_VISIBLE) != 0) {
                    if (pending != null) {
                        queue.removeCallbacks(pending);
                        if (!queue.post(pending)) reset();
                    } else if (visibleToken == null) {
                        source = handoff.take(target, target, SystemClock.elapsedRealtime());
                        if (source != null || always) visibleToken = key;
                    }
                } else if (visibleToken == key && pending == null) {
                    long ticket = ++generation;
                    pending = () -> restore(ops, target, key, ticket);
                    if (!queue.postDelayed(pending, ReturnSession.delay(delay))) reset();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    private void restore(Object ops, String target, Object key, long ticket) {
        if (failed) return;
        try {
            String configured = configured();
            boolean always = ReturnSession.everyHide(prefs);
            synchronized (lock) {
                if (ticket != generation || visibleToken != key || pending == null) return;
                String original = source;
                reset();
                Object value = controller(ops);
                if (value == null || !target.equals(configured) || !target.equals(current.get(value))
                        || (original == null && !always)) return;
                Object imms = service.get(ops);
                for (Object item : (List<?>) enabled.invoke(imms, 0, Process.SYSTEM_UID)) {
                    String id = ((InputMethodInfo) item).getId();
                    if (!BridgeConfig.isSamsungActive(id) || (original != null && !original.equals(id))) continue;
                    select.invoke(imms, -1, 0, id);
                    if (id.equals(selected.get(value))) Log.i(TAG, "System restored Samsung keyboard");
                    return;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            disable(e);
        }
    }

    private void reset() {
        visibleToken = null;
        source = null;
        pending = null;
    }

    private void disable(Throwable error) {
        failed = true;
        Log.w(TAG, "System IME return disabled for this boot", error);
    }
}
