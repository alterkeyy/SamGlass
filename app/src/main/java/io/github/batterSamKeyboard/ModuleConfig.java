package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

final class ModuleConfig {
    static final Uri CHANGES = DictationProvider.URI.buildUpon().appendPath("changes").build();
    static final int[] MAX = {100, 255, 255, 48, 100, 255, 48, 100, 255, 48};
    static final int[] DEFAULT = {48, 160, 184, 22, 48, 160, 22, 48, 160, 22};
    static final String[] KEYS = {"blur", "tint", "keys", "radius", "topBlur", "topTint", "topRadius", "bottomBlur", "bottomTint", "bottomRadius"};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("samglass", Context.MODE_PRIVATE);
    }

    static int clamp(int i, int value) {
        return Math.max(0, Math.min(MAX[i], value));
    }

    static Bundle appearance(SharedPreferences p) {
        Bundle b = new Bundle();
        for (int i = 0; i < KEYS.length; i++) {
            b.putInt(KEYS[i], clamp(i, p.getInt(KEYS[i], DEFAULT[i])));
        }
        for (String k : new String[]{"glass", "stroke", "top", "bottom"}) {
            b.putBoolean(k, p.getBoolean(k, k.equals("stroke") || k.equals("top") || k.equals("bottom")));
        }
        b.putInt("edgeStrength", Math.max(0, Math.min(100, p.getInt("edgeStrength", 50))));
        Corners.read(p, b);
        return b;
    }

    static Bundle read(Context c) {
        SharedPreferences p = prefs(c);
        Bundle b = appearance(p);
        b.putBoolean("dictionary", p.getBoolean("dictionary", false));
        b.putString("items", p.getString("items", "[]"));
        b.putStringArrayList("excluded", new java.util.ArrayList<>(p.getStringSet("excluded", java.util.Collections.emptySet())));
        b.putStringArrayList("included", new java.util.ArrayList<>(p.getStringSet("included", java.util.Collections.emptySet())));
        b.putLong("probe", p.getLong("probe", 0));
        b.putLong("revision", p.getLong("revision", 0));
        return b;
    }

    static void changed(Context c) {
        c.getContentResolver().notifyChange(CHANGES, null, false);
    }
}
