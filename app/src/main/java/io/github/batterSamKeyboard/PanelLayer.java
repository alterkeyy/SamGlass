package io.github.batterSamKeyboard;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;

/** Only paint containers. Never inspect clipboard contents, thumbnails or emoji labels. */
final class PanelLayer {
    private Drawable source;
    private int original;
    private int applied;

    static boolean matches(String id, boolean insidePanel) {
        if (!insidePanel) return false;
        return switch (id) {
            case "expression_board_area", "expression_effect_view",
                    "expression_bg_effect_view", "clipboardPanel", "contentPanel",
                    "emoticon_app_bar", "collapsing_appbar_title_layout_parent",
                    "collapsing_appbar_title_layout", "category_layout", "item_clipboard_layout" -> true;
            default -> false;
        };
    }

    void update(View v, int opacity) {
        Drawable next = v.getBackground();
        if (next == null || next instanceof RippleDrawable || v.isPressed() || v.isSelected()
                || v.isActivated()) {
            restore();
            return;
        }
        if (next != source) {
            restore();
            source = next;
            original = source.getAlpha();
        } else if (source.getAlpha() != applied) {
            original = source.getAlpha();
        }
        int alpha = Math.round(original * opacity / 255f);
        if (source.getAlpha() != alpha) source.setAlpha(alpha);
        applied = source.getAlpha();
    }

    void restore() {
        if (source != null && source.getAlpha() == applied) source.setAlpha(original);
        source = null;
    }
}
