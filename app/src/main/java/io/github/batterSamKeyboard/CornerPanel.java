package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.util.function.IntConsumer;

final class CornerPanel {
    private final Context context;
    private final SharedPreferences prefs;
    private final LinearLayout editor, controls;
    private final View sample;
    private final GradientDrawable shape = new GradientDrawable();
    private final MaterialButtonToggleGroup modes;
    private String region;

    CornerPanel(LinearLayout card, SharedPreferences prefs) {
        this.prefs = prefs;
        context = card.getContext();
        MaterialSwitch enabled = new MaterialSwitch(context);
        enabled.setText("启用圆角");
        enabled.setChecked(prefs.getBoolean("rounding", true));
        enabled.setMinHeight(dp(48));
        enabled.setTextSize(16);
        enabled.setSwitchPadding(dp(12));
        card.addView(enabled, -1, -2);
        editor = column();
        card.addView(editor);
        editor.setVisibility(enabled.isChecked() ? View.VISIBLE : View.GONE);
        enabled.setOnCheckedChangeListener((v, on) -> {
            prefs.edit().putBoolean("rounding", on).apply();
            editor.setVisibility(on ? View.VISIBLE : View.GONE);
            ModuleConfig.changed(context);
        });

        int selected = Math.max(0, Math.min(2, prefs.getInt("cornerRegion", 0)));
        region = Corners.REGIONS[selected];
        group(new String[]{"顶部", "键盘", "底部"}, selected, this::select);
        TextView preview = new TextView(context);
        sample = preview;
        preview.setText("圆角预览");
        preview.setGravity(Gravity.CENTER);
        preview.setTextColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorOnSecondaryContainer));
        shape.setColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorSecondaryContainer));
        preview.setBackground(shape);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(96));
        params.setMargins(dp(16), dp(12), dp(16), dp(12));
        editor.addView(preview, params);
        modes = group(Corners.MODES, Corners.mode(prefs, region), mode -> {
            prefs.edit().putInt(region + "Mode", mode).apply();
            render();
            ModuleConfig.changed(context);
        });
        controls = column();
        editor.addView(controls);
        render();
    }

    private int dp(int n) {
        return Math.round(n * context.getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private MaterialButtonToggleGroup group(String[] titles, int checked, IntConsumer select) {
        MaterialButtonToggleGroup group = new MaterialButtonToggleGroup(context);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        for (String title : titles) {
            MaterialButton button = new MaterialButton(context, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            button.setId(View.generateViewId());
            button.setText(title);
            button.setMinWidth(0);
            button.setPaddingRelative(dp(3), 0, dp(3), 0);
            button.setTextSize(13);
            button.setMinHeight(dp(48));
            group.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        }
        editor.addView(group, -1, -2);
        group.check(group.getChildAt(checked).getId());
        group.addOnButtonCheckedListener((buttons, id, on) -> {
            if (on) select.accept(buttons.indexOfChild(buttons.findViewById(id)));
        });
        return group;
    }

    private void select(int index) {
        region = Corners.REGIONS[index];
        prefs.edit().putInt("cornerRegion", index).apply();
        modes.check(modes.getChildAt(Corners.mode(prefs, region)).getId());
        render();
    }

    private void render() {
        controls.removeAllViews();
        int mode = Corners.mode(prefs, region);
        if (mode == 0) {
            slider(controls, "全部", 0, mode);
        } else if (mode == 1) {
            slider(controls, "上方", 0, mode);
            slider(controls, "下方", 2, mode);
        } else {
            for (int[] pair : new int[][]{{0, 1}, {3, 2}}) {
                LinearLayout row = new LinearLayout(context);
                controls.addView(row);
                for (int index : pair) {
                    LinearLayout cell = column();
                    row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
                    slider(cell, Corners.NAMES[index], index, mode);
                }
            }
        }
        updateShape();
    }

    private void slider(LinearLayout parent, String label, int index, int mode) {
        String key = Corners.valueKey(region, mode, index);
        int value = Corners.value(prefs, region, mode, index);
        TextView caption = new TextView(context);
        caption.setGravity(Gravity.CENTER);
        caption.setText(label + "  " + value + " dp");
        caption.setMinHeight(dp(36));
        caption.setTextColor(MaterialColors.getColor(parent, com.google.android.material.R.attr.colorPrimary));
        parent.addView(caption, -1, -2);
        Slider slider = new Slider(context);
        slider.setValueTo(48);
        slider.setStepSize(1);
        slider.setTickVisible(false);
        slider.setTrackHeight(dp(6));
        slider.setValue(value);
        slider.setContentDescription(label + "圆角");
        slider.addOnChangeListener((s, v, user) -> {
            if (!user) return;
            caption.setText(label + "  " + Math.round(v) + " dp");
            prefs.edit().putInt(key, Math.round(v)).apply();
            updateShape();
            ModuleConfig.changed(context);
        });
        parent.addView(slider);
    }

    private void updateShape() {
        shape.setCornerRadii(Corners.pixels(ModuleConfig.read(context), region,
                sample.getResources().getDisplayMetrics().density, false, false));
    }
}
