package io.github.batterSamKeyboard;

import android.graphics.drawable.ColorDrawable;
import android.view.View;

/** Clear only the idle candidate tile. Its text and ripple live on child views. */
final class CandidateLayer {
    private ColorDrawable fill;
    private int originalColor;

    void apply(View view, boolean enabled) {
        if (!enabled || !(view.getBackground() instanceof ColorDrawable next)
                || view.isPressed() || view.isSelected() || view.isActivated()) {
            restore();
            return;
        }
        if (next != fill) {
            restore();
            fill = (ColorDrawable) next.mutate();
        }
        // RecyclerView may reuse both the tile and its drawable for another candidate.
        if (fill.getAlpha() != 0) {
            originalColor = fill.getColor();
            fill.setAlpha(0);
        }
    }

    void restore() {
        if (fill != null && fill.getAlpha() == 0 && originalColor != 0) fill.setColor(originalColor);
        fill = null;
        originalColor = 0;
    }
}
