package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.oneuiproject.oneui.widget.CardItemView;

/** One UI card item with an optional sibling control for radio choices. */
final class PreferenceRow extends LinearLayout {
    final CardItemView item;
    final TextView title;
    final ImageView end;

    PreferenceRow(Context context, String label, int leading, int trailing) {
        super(context);
        setGravity(Gravity.CENTER_VERTICAL);
        item = new CardItemView(context);
        item.setTitle(label);
        title = item.getTitleView();
        addView(item, new LayoutParams(0, -2, 1));
        if (leading != 0) symbol(leading);
        end = trailing == 0 ? null : item.getEndImageView();
        if (end != null) {
            end.setImageDrawable(OneUi.icon(context, trailing, context.getColor(R.color.settings_detail)));
        }
        item.setOnClickListener(v -> performClick());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void summary(CharSequence text) {
        item.setSummary(text);
    }

    void appIcon(Drawable logo) {
        item.setIconSize(OneUi.dp(getContext(), 36));
        item.setIcon(logo);
    }

    void symbol(int resource) {
        item.setIconSize(OneUi.dp(getContext(), 25));
        item.setIcon(OneUi.icon(getContext(), resource, OneUi.accent(getContext())));
    }

    void highlight(boolean on) {
        item.setSummaryUserUpdatable(on);
        title.setTextColor(on ? OneUi.accent(getContext()) : getContext().getColor(R.color.settings_text));
    }
}
