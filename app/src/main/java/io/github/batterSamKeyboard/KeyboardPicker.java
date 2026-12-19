package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.radiobutton.MaterialRadioButton;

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
        items.setPadding(dp(20), dp(12), dp(20), dp(24));
        scroll.addView(items);
        View grip = new View(theme);
        android.graphics.drawable.GradientDrawable gripShape = new android.graphics.drawable.GradientDrawable();
        gripShape.setColor(MaterialColors.getColor(items, com.google.android.material.R.attr.colorOutlineVariant));
        gripShape.setCornerRadius(dp(2));
        grip.setBackground(gripShape);
        LinearLayout.LayoutParams gripParams = new LinearLayout.LayoutParams(dp(34), dp(4));
        gripParams.gravity = Gravity.CENTER_HORIZONTAL;
        items.addView(grip, gripParams);
        LinearLayout heading = new LinearLayout(theme);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(theme);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge);
        title.setText("选择输入法");
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialButton close = new MaterialButton(theme, null, com.google.android.material.R.attr.materialIconButtonStyle);
        close.setIconResource(R.drawable.ic_close);
        close.setContentDescription("关闭");
        close.setOnClickListener(v -> dismiss());
        heading.addView(close, dp(48), dp(48));
        heading.setMinimumHeight(dp(68));
        items.addView(heading, -1, -2);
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
        MaterialRadioButton radio = new MaterialRadioButton(getContext());
        radio.setChecked(selected);
        radio.setClickable(false);
        radio.setFocusable(false);
        radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(radio, dp(36), dp(44));
        row.setSelected(selected);
        row.setOnClickListener(v -> {
            choose.accept(id);
            dismiss();
        });
        items.addView(row);
    }

    private int dp(int value) { return Math.round(value * getContext().getResources().getDisplayMetrics().density); }
}
