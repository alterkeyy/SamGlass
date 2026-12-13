package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;

/** One touch target with an optional leading icon, detail and trailing indicator. */
final class PreferenceRow extends LinearLayout {
    final ImageView icon, end;
    final TextView title, detail;

    PreferenceRow(Context context, String text, int leading, int trailing) {
        super(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(dp(56));
        setPaddingRelative(dp(10), dp(8), dp(10), dp(8));
        icon = new ImageView(context);
        LayoutParams start = new LayoutParams(dp(36), dp(36));
        start.setMarginEnd(dp(12));
        addView(icon, start);
        if (leading == 0) icon.setVisibility(GONE);
        else symbol(leading);

        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        addView(labels, new LayoutParams(0, -2, 1));
        title = new TextView(context);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        title.setText(text);
        labels.addView(title);
        detail = new TextView(context);
        detail.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
        detail.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
        detail.setVisibility(GONE);
        labels.addView(detail);

        end = new ImageView(context);
        end.setImageTintList(ColorStateList.valueOf(color(com.google.android.material.R.attr.colorOnSurfaceVariant)));
        end.setImageResource(trailing);
        if (trailing == 0) end.setVisibility(GONE);
        LayoutParams last = new LayoutParams(dp(20), dp(20));
        last.setMarginStart(dp(8));
        addView(end, last);
        setFocusable(true);
        highlight(false);
    }

    void summary(CharSequence text) {
        detail.setText(text);
        detail.setVisibility(text == null || text.length() == 0 ? GONE : VISIBLE);
    }

    void appIcon(Drawable logo) {
        icon.setVisibility(VISIBLE);
        icon.setPadding(0, 0, 0, 0);
        icon.setImageTintList(null);
        icon.setBackground(null);
        icon.setImageDrawable(logo);
    }

    void symbol(int resource) {
        icon.setVisibility(VISIBLE);
        icon.setImageResource(resource);
        icon.setImageTintList(ColorStateList.valueOf(color(com.google.android.material.R.attr.colorPrimary)));
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        icon.setBackground(round(color(com.google.android.material.R.attr.colorSurfaceContainerHigh), 14));
    }

    void highlight(boolean on) {
        int base = on ? color(com.google.android.material.R.attr.colorSecondaryContainer) : 0;
        int ripple = color(com.google.android.material.R.attr.colorControlHighlight);
        setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), round(base, 18), round(0xffffffff, 18)));
    }

    private GradientDrawable round(int fill, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(radius));
        d.setColor(fill);
        return d;
    }

    private int color(int attr) { return MaterialColors.getColor(this, attr); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
