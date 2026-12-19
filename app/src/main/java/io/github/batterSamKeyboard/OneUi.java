package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.SeslSeekBar;
import androidx.core.content.ContextCompat;

import dev.oneuiproject.oneui.widget.SeekBarPlus;
import dev.oneuiproject.oneui.widget.SwitchItemView;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class OneUi {
    private OneUi() {}

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static int accent(Context context) {
        TypedValue color = new TypedValue();
        if (context.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, color, true)) {
            return color.resourceId == 0 ? color.data : context.getColor(color.resourceId);
        }
        return context.getColor(R.color.settings_accent);
    }

    static Drawable icon(Context context, int id, int tint) {
        Drawable icon = ContextCompat.getDrawable(context, id).mutate();
        icon.setTint(tint);
        return icon;
    }

    static void inset(LinearLayout parent, View child, int vertical) {
        int side = dp(parent.getContext(), 22);
        int gap = dp(parent.getContext(), vertical);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(side, gap, side, gap);
        parent.addView(child, params);
    }

    static SwitchItemView toggle(LinearLayout parent, String title, boolean checked) {
        SwitchItemView row = (SwitchItemView) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.one_switch, parent, false);
        row.setTitle(title);
        row.setChecked(checked);
        parent.addView(row);
        return row;
    }

    static void onChange(SwitchItemView row, Consumer<Boolean> listener) {
        row.setOnCheckedChangedListener((id, checked) -> {
            listener.accept(checked);
            return kotlin.Unit.INSTANCE;
        });
    }

    static GradientDrawable panel(Context context, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(context.getColor(R.color.dock_panel));
        shape.setCornerRadius(dp(context, radius));
        shape.setStroke(dp(context, 1), context.getColor(R.color.dock_rim));
        return shape;
    }

    static AlertDialog.Builder dialog(Context context) {
        return new AlertDialog.Builder(context) {
            @Override public AlertDialog create() {
                AlertDialog dialog = super.create();
                Window window = dialog.getWindow();
                if (window == null) return dialog;
                GradientDrawable shape = panel(context, 32);
                if (Build.VERSION.SDK_INT >= 31
                        && context.getSystemService(WindowManager.class).isCrossWindowBlurEnabled()) {
                    window.setBackgroundBlurRadius(dp(context, 20));
                    shape.setAlpha(235);
                }
                window.setBackgroundDrawable(new InsetDrawable(shape, dp(context, 10)));
                window.setDimAmount(0.32f);
                window.setElevation(dp(context, 12));
                return dialog;
            }
        };
    }

    static Button action(LinearLayout parent, String title, boolean primary, Runnable command) {
        Button button = (Button) LayoutInflater.from(parent.getContext()).inflate(
                primary ? R.layout.one_action : R.layout.one_secondary, parent, false);
        button.setText(title);
        button.setOnClickListener(v -> command.run());
        inset(parent, button, 6);
        return button;
    }

    static EditText editor(LinearLayout parent, String hint, boolean clear) {
        Context context = parent.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText editor = new AppCompatEditText(context);
        editor.setHint(hint);
        editor.setMinHeight(dp(context, 52));
        editor.setTextSize(17);
        editor.setTextColor(context.getColor(R.color.settings_text));
        row.addView(editor, new LinearLayout.LayoutParams(0, -2, 1));
        if (clear) {
            ImageButton reset = new ImageButton(context, null, androidx.appcompat.R.attr.actionButtonStyle);
            reset.setImageDrawable(icon(context, R.drawable.ic_close, context.getColor(R.color.settings_detail)));
            reset.setContentDescription("清空" + hint);
            reset.setOnClickListener(v -> editor.setText(""));
            reset.setVisibility(View.GONE);
            editor.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    reset.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                }
                @Override public void afterTextChanged(android.text.Editable text) {}
            });
            row.addView(reset, dp(context, 48), dp(context, 48));
        }
        inset(parent, row, 4);
        return editor;
    }

    static void seek(LinearLayout parent, String title, int max, int value, int step, IntConsumer changed) {
        SeekBarPlus bar = new SeekBarPlus(parent.getContext());
        bar.setCenterBasedBar(false);
        bar.setMode(androidx.appcompat.widget.SeslProgressBar.MODE_EXPAND);
        bar.setMax(max / step);
        bar.setProgress(Math.round((float) value / step));
        bar.setContentDescription(title);
        bar.setMinimumHeight(dp(parent.getContext(), 48));
        bar.setOnSeekBarChangeListener(new SeslSeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeslSeekBar view, int progress, boolean user) {
                if (user) changed.accept(progress * step);
            }
            @Override public void onStartTrackingTouch(SeslSeekBar view) {}
            @Override public void onStopTrackingTouch(SeslSeekBar view) {}
        });
        inset(parent, bar, 0);
    }
}
