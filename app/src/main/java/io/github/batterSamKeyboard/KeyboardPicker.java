package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatRadioButton;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;
import java.util.function.Consumer;

final class KeyboardPicker extends BottomSheetDialog {
    private final LinearLayout items;
    private final Consumer<String> choose;

    KeyboardPicker(Context context, List<InputMethodInfo> available, String current,
                   Consumer<String> choose, Runnable manage) {
        super(context);
        this.choose = choose;
        Context theme = getContext();
        ScrollView scroll = new ScrollView(theme);
        items = new LinearLayout(theme);
        items.setOrientation(LinearLayout.VERTICAL);
        items.setId(R.id.keyboard_options);
        items.setPadding(0, dp(12), 0, dp(24));
        scroll.addView(items);
        View grip = new View(theme);
        android.graphics.drawable.GradientDrawable gripShape = new android.graphics.drawable.GradientDrawable();
        gripShape.setColor(theme.getColor(R.color.settings_detail));
        gripShape.setCornerRadius(dp(2));
        grip.setBackground(gripShape);
        LinearLayout.LayoutParams gripParams = new LinearLayout.LayoutParams(dp(34), dp(4));
        gripParams.gravity = Gravity.CENTER_HORIZONTAL;
        items.addView(grip, gripParams);
        LinearLayout heading = new LinearLayout(theme);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(theme);
        title.setTextSize(21);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.getColor(R.color.settings_text));
        title.setText("选择输入法");
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        ImageButton close = new ImageButton(theme, null, androidx.appcompat.R.attr.actionButtonStyle);
        close.setImageDrawable(OneUi.icon(theme, R.drawable.ic_close, theme.getColor(R.color.settings_text)));
        close.setContentDescription("关闭");
        close.setOnClickListener(v -> dismiss());
        heading.addView(close, dp(48), dp(48));
        heading.setMinimumHeight(dp(68));
        OneUi.inset(items, heading, 0);
        option(null, current);
        for (InputMethodInfo info : available) option(info, current);
        PreferenceRow settings = new PreferenceRow(theme, "管理系统键盘", R.drawable.ic_settings, R.drawable.ic_arrow);
        settings.summary(available.isEmpty() ? "启用其他输入法后，回到这里选择" : "添加或启用其他输入法");
        settings.setOnClickListener(v -> {
            dismiss();
            manage.run();
        });
        LinearLayout.LayoutParams footer = new LinearLayout.LayoutParams(-1, -2);
        footer.topMargin = dp(16);
        items.addView(settings, footer);
        setContentView(scroll);
        View sheet = findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) {
            sheet.setBackground(OneUi.panel(theme, 32));
            sheet.setClipToOutline(true);
            sheet.setElevation(dp(10));
        }
        getBehavior().setMaxWidth(dp(520));
        getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    private void option(InputMethodInfo info, String current) {
        String id = info == null ? BridgeConfig.PICKER : info.getId();
        boolean selected = id.equals(current);
        String title = info == null ? "每次询问" : info.loadLabel(getContext().getPackageManager()).toString();
        PreferenceRow row = new PreferenceRow(getContext(), title, R.drawable.ic_select, 0);
        if (info == null) row.summary("每次使用时打开系统选择器");
        else {
            Drawable logo = info.loadIcon(getContext().getPackageManager());
            if (logo != null) row.appIcon(logo);
        }
        row.highlight(selected);
        AppCompatRadioButton radio = new AppCompatRadioButton(getContext());
        radio.setChecked(selected);
        radio.setClickable(false);
        radio.setFocusable(false);
        radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams indicator = new LinearLayout.LayoutParams(dp(40), dp(48));
        indicator.setMarginEnd(dp(16));
        row.addView(radio, indicator);
        row.setSelected(selected);
        row.setOnClickListener(v -> {
            choose.accept(id);
            dismiss();
        });
        items.addView(row);
    }

    private int dp(int value) { return Math.round(value * getContext().getResources().getDisplayMetrics().density); }
}
