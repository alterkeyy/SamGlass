package io.github.batterSamKeyboard;

import android.view.View;
import android.view.ViewParent;

/** The expanded pager is wrapped in an anonymous FrameLayout and LinearLayout. */
final class ToolbarMenu {
    static View container(View pager) {
        View child = pager;
        for (ViewParent parent = pager.getParent(); parent instanceof View view; parent = view.getParent()) {
            if ("layout_body_overlay".equals(Glass.name(view, view.getId()))) return child;
            child = view;
        }
        return null;
    }

    private float savedAlpha;
    private boolean concealed;

    void conceal(View view, boolean hide) {
        if (hide && (!concealed || view.getAlpha() != 0)) {
            savedAlpha = view.getAlpha();
            view.setAlpha(0);
            concealed = true;
        } else if (!hide && concealed) {
            if (view.getAlpha() == 0) view.setAlpha(savedAlpha);
            concealed = false;
        }
    }
}
