package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.tabs.TabLayout;

import dev.oneuiproject.oneui.widget.RoundedTabLayout;
import dev.oneuiproject.oneui.widget.SwitchItemView;

import java.util.function.IntConsumer;

final class CornerPanel {
    private final Context context;
    private final SharedPreferences prefs;
    private final LinearLayout editor, controls;
    private final View sample;
    private final GradientDrawable shape = new GradientDrawable();
    private final RoundedTabLayout modes;
    private String region;

    CornerPanel(LinearLayout card, SharedPreferences prefs) {
        this.prefs = prefs;
        context = card.getContext();
        SwitchItemView enabled = OneUi.toggle(card, "启用圆角", prefs.getBoolean("rounding", true));
        editor = column();
        card.addView(editor);
        editor.setVisibility(enabled.isChecked() ? View.VISIBLE : View.GONE);
        OneUi.onChange(enabled, on -> {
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
        preview.setTextColor(OneUi.accent(context));
        shape.setColor(context.getColor(R.color.settings_subtle));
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

    private RoundedTabLayout group(String[] titles, int checked, IntConsumer select) {
        RoundedTabLayout group = new RoundedTabLayout(context);
        group.setSelectedTabIndicatorColor(android.graphics.Color.TRANSPARENT);
        for (String title : titles) group.addTab(group.newTab().setText(title), false);
        group.selectTab(group.getTabAt(checked));
        group.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { select.accept(tab.getPosition()); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        OneUi.inset(editor, group, 8);
        return group;
    }

    private void select(int index) {
        region = Corners.REGIONS[index];
        prefs.edit().putInt("cornerRegion", index).apply();
        modes.selectTab(modes.getTabAt(Corners.mode(prefs, region)));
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
        caption.setText(context.getString(R.string.corner_value, label, value));
        caption.setMinHeight(dp(36));
        caption.setTextColor(OneUi.accent(context));
        parent.addView(caption, -1, -2);
        OneUi.seek(parent, label + "圆角", 48, value, 1, v -> {
            caption.setText(context.getString(R.string.corner_value, label, v));
            prefs.edit().putInt(key, v).apply();
            updateShape();
            ModuleConfig.changed(context);
        });
    }

    private void updateShape() {
        shape.setCornerRadii(Corners.pixels(ModuleConfig.read(context), region,
                sample.getResources().getDisplayMetrics().density, false, false));
    }
}
