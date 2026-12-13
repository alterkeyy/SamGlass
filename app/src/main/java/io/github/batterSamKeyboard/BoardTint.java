package io.github.batterSamKeyboard;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

/** A solid fill above the IME's native blur, below all the actual keys and panels. */
final class BoardTint {
    private final GradientDrawable tint = new GradientDrawable();
    private Drawable original;
    private int savedAlpha;

    static boolean isSolid(Drawable shape) {
        return shape instanceof ColorDrawable
                || (shape instanceof GradientDrawable gradient && gradient.getColor() != null
                    && gradient.getColors() == null);
    }

    static int argb(int color, int opacity) {
        return (color & 0xffffff) | (opacity << 24);
    }

    void attach(View view, Drawable image, int color, int opacity, float[] radii, int top, int bottom) {
        original = image;
        if (original != null) savedAlpha = original.getAlpha();
        tint.setColor(argb(color, opacity));
        tint.setCornerRadii(radii);
        tint.setBounds(0, top, view.getWidth(), view.getHeight() - bottom);
        view.getOverlay().add(tint);
        sync();
    }

    void sync() {
        if (original != null && original.getAlpha() != 0) {
            savedAlpha = original.getAlpha();
            original.setAlpha(0);
        }
    }

    void detach(View view) {
        view.getOverlay().remove(tint);
        if (original != null && original.getAlpha() == 0) original.setAlpha(savedAlpha);
        original = null;
    }
}
