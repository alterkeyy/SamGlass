package io.github.batterSamKeyboard;

import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.WindowManager;

import java.lang.reflect.Method;

final class NativeBlur {
    private static Object call(Object target, String name, Object... args) throws ReflectiveOperationException {
        Class<?>[] types = new Class<?>[args.length];
        if (args.length == 4) java.util.Arrays.fill(types, float.class);
        if (args.length == 1) {
            types[0] = name.equals("semSetBlurInfo") ? Class.forName("android.view.SemBlurInfo")
                    : args[0] instanceof Integer ? int.class : float.class;
        }
        Method method = target.getClass().getMethod(name, types);
        method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static void corners(Object target, String method, float[] r) throws ReflectiveOperationException {
        if (!Corners.uniform(r)) {
            try {
                call(target, method, r[0], r[2], r[4], r[6]);
                return;
            } catch (NoSuchMethodException ignored) {
                // Older builds expose only uniform blur. Keep the custom tint and outline.
                call(target, method, 0f);
                return;
            }
        }
        call(target, method, r[0]);
    }

    private Drawable blur;
    private Object original;
    private boolean samsung;

    String apply(View view, int strength, float[] radii) {
        return apply(view, strength, radii, 0);
    }

    String apply(View view, int strength, float[] radii, int tint) {
        if (strength == 0) return "模糊已关闭";
        if (Build.VERSION.SDK_INT < 31) return "系统不支持窗口模糊";
        try {
            WindowManager wm = view.getContext().getSystemService(WindowManager.class);
            if (wm != null && wm.isCrossWindowBlurEnabled()) {
                Object root = call(view, "getViewRootImpl");
                blur = (Drawable) call(root, "createBackgroundBlurDrawable");
                blur.setBounds(0, 0, view.getWidth(), view.getHeight());
                call(blur, "setBlurRadius", strength);
                corners(blur, "setCornerRadius", radii);
                view.getOverlay().add(blur);
                return "Android BackgroundBlurDrawable";
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            clear(view);
        }
        try {
            Class<?> builder = Class.forName("android.view.SemBlurInfo$Builder");
            Object info = builder.getConstructor(int.class).newInstance(0);
            call(info, "setRadius", strength);
            corners(info, "setBackgroundCornerRadius", radii);
            call(info, "setBackgroundColor", tint);
            try {
                original = call(view, "semGetBlurInfo");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                original = null;
            }
            call(view, "semSetBlurInfo", call(info, "build"));
            samsung = true;
            return "已请求三星 SemBlurInfo";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return "系统模糊不可用";
        }
    }

    void clear(View view) {
        if (blur != null) {
            view.getOverlay().remove(blur);
            blur.setVisible(false, false);
            blur = null;
        }
        if (samsung) {
            try {
                call(view, "semSetBlurInfo",
                        original);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Some One UI versions remove the native layer on detach.
            }
            samsung = false;
        }
    }
}
