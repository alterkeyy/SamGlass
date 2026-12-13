package io.github.batterSamKeyboard;

import android.content.SharedPreferences;
import android.graphics.Outline;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;

/** Physical corners, clockwise from the top left. */
final class Corners {
    static final String[] REGIONS = {"top", "body", "bottom"};
    static final String[] NAMES = {"左上", "右上", "右下", "左下"};
    private static final String[] SUFFIX = {"TL", "TR", "BR", "BL"};

    static String key(String region, int index) {
        return region + "Corner" + SUFFIX[index];
    }

    static final String[] MODES = {"统一", "上下分别", "四角独立"};

    static int mode(SharedPreferences prefs, String region) {
        return Math.max(0, Math.min(2, prefs.getInt(region + "Mode", region.equals("body") ? 0 : 1)));
    }

    static String valueKey(String region, int mode, int index) {
        if (mode == 0) return region + "All";
        if (mode == 1) return region + (index < 2 ? "Upper" : "Lower");
        return key(region, index);
    }

    static int value(SharedPreferences prefs, String region, int mode, int index) {
        boolean outer = region.equals("top") ? index < 2 : region.equals("bottom") && index >= 2;
        int old = prefs.getInt(region.equals("body") ? "radius" : region + "Radius", 22);
        int def = outer || (mode == 0 && !region.equals("body")) ? old : 0;
        return Math.max(0, Math.min(48, prefs.getInt(valueKey(region, mode, index), def)));
    }

    static void read(SharedPreferences prefs, Bundle result) {
        result.putBoolean("joined", prefs.getBoolean("joined", true));
        boolean enabled = prefs.getBoolean("rounding", true);
        for (String region : REGIONS) {
            int mode = mode(prefs, region);
            for (int i = 0; i < 4; i++) {
                result.putInt(key(region, i), enabled ? value(prefs, region, mode, i) : 0);
            }
        }
    }

    static boolean same(Bundle a, Bundle b) {
        if (a.getBoolean("joined") != b.getBoolean("joined")) return false;
        for (String region : REGIONS) {
            for (int i = 0; i < 4; i++) {
                String key = key(region, i);
                if (a.getInt(key) != b.getInt(key)) return false;
            }
        }
        return true;
    }

    static boolean merge(Bundle b, String bar) {
        if (!b.getBoolean("joined") || !b.getBoolean(bar)) return false;
        int start = bar.equals("top") ? 2 : 0;
        for (int i = start; i < start + 2; i++) {
            if (b.getInt(key(bar, i)) != 0 || b.getInt(key("body", (i + 2) % 4)) != 0) return false;
        }
        return true;
    }

    static float[] pixels(Bundle settings, String region, float density, boolean mergeTop, boolean mergeBottom) {
        float[] r = new float[8];
        for (int i = 0; i < 4; i++) {
            String from = i < 2 && mergeTop ? "top" : i >= 2 && mergeBottom ? "bottom" : region;
            r[2 * i] = r[2 * i + 1] = density * settings.getInt(key(from, i));
        }
        return r;
    }

    static boolean uniform(float[] r) {
        return r[0] == r[2] && r[0] == r[4] && r[0] == r[6];
    }

    static void outline(Outline out, int width, int top, int bottom, float[] r) {
        if (uniform(r)) {
            out.setRoundRect(0, top, width, bottom, r[0]);
        } else {
            Path path = new Path();
            path.addRoundRect(0, top, width, bottom, r, Path.Direction.CW);
            if (Build.VERSION.SDK_INT >= 30) out.setPath(path);
            else out.setConvexPath(path);
        }
    }
}
