package io.github.batterSamKeyboard;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends AppCompatActivity {
    private static final String PICKER_LABEL = "每次使用系统选择器";

    private SharedPreferences preferences;
    private boolean preferencesShared;
    private LinearLayout screen;
    private LinearLayout content;
    private MaterialAutoCompleteTextView targetField;
    private TextView targetDetails;
    private TextView status;
    private TextInputLayout selectorField;
    private TextInputEditText selector;
    private TextInputEditText targetMic;
    private MaterialSwitch enabled;
    private MaterialSwitch diagnostics;
    private MaterialSwitch previewAutoStart;
    private TextInputEditText sample;
    private boolean previewActive;
    private String selectedTarget;
    private final List<InputMethodInfo> targets = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        DynamicColors.applyToActivityIfAvailable(this);
        openPreferences();
        selectedTarget = state == null
                ? preferences.getString(BridgeConfig.TARGET, "") : state.getString("target", "");
        setContentView(createScreen());

        LinearLayout overview = addCard("模块状态");
        status = addText(overview, "", com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        ViewCompat.setAccessibilityLiveRegion(status, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        enabled = addSwitch(overview, "接管三星语音按钮", preferences.getBoolean(BridgeConfig.ENABLED, true));

        LinearLayout routing = addCard("目标输入法");
        TextInputLayout target = addField(routing, "选择已启用的输入法", "输入法的启用权限由 Android 管理。",
                TextInputLayout.END_ICON_DROPDOWN_MENU);
        targetField = new MaterialAutoCompleteTextView(target.getContext());
        targetField.setId(View.generateViewId());
        targetField.setInputType(InputType.TYPE_NULL);
        target.addView(targetField);
        targetField.setOnItemClickListener((parent, view, position, id) -> {
            String choice = position == 0 ? BridgeConfig.PICKER : targets.get(position - 1).getId();
            if (!selectedTarget.equals(choice)) {
                selectedTarget = choice;
                targetMic.setText("");
            }
            displayTarget();
        });
        targetDetails = addText(routing, "", com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
        targetDetails.setTextIsSelectable(true);
        addButton(routing, "管理系统键盘", false, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (ActivityNotFoundException missing) {
                notifyUser("系统未提供键盘设置页面。");
            }
        });

        LinearLayout trigger = addCard("三星麦克风");
        selectorField = addField(trigger, "按钮资源 ID 或无障碍描述",
                "使用完整资源名称，或填入按钮的完整无障碍描述。", TextInputLayout.END_ICON_CLEAR_TEXT);
        selector = new TextInputEditText(selectorField.getContext());
        selector.setSingleLine();
        selector.setText(state == null ? preferences.getString(BridgeConfig.SELECTOR, "")
                : state.getString("selector", ""));
        selectorField.addView(selector);
        diagnostics = addSwitch(trigger, "记录按钮资源 ID", preferences.getBoolean(BridgeConfig.DIAGNOSTICS, false));
        addText(trigger, "在 LSPosed 日志中查找 SamGlass；仅记录按钮资源名。",
                com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        addButton(trigger, "保存设置", true, this::save);
        addButton(trigger, "暂停接管", false, this::pause);

        LinearLayout automation = addCard("自动开始听写（实验）");
        previewAutoStart = addSwitch(automation, "仅在下方试写区允许自动听写",
                preferences.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false));
        TextInputLayout micField = addField(automation, "目标键盘麦克风按钮",
                "仅固定目标可用。填写完整资源 ID 或无障碍描述，并把目标键盘加入 LSPosed 作用域。"
                        + "在其他应用中请手动点目标键盘的麦克风。",
                TextInputLayout.END_ICON_CLEAR_TEXT);
        targetMic = new TextInputEditText(micField.getContext());
        targetMic.setSingleLine();
        targetMic.setText(state == null ? preferences.getString(BridgeConfig.TARGET_MIC, "")
                : state.getString("targetMic", ""));
        micField.addView(targetMic);
        addButton(automation, "保存自动听写设置", false, this::save);

        LinearLayout verify = addCard("听写试用");
        TextInputLayout test = addField(verify, "试写区", "打开键盘后，点击语音按钮并说一句话。",
                TextInputLayout.END_ICON_CLEAR_TEXT);
        sample = new TextInputEditText(test.getContext());
        sample.setId(View.generateViewId());
        sample.setOnFocusChangeListener((view, focused) -> updatePreview(focused));
        sample.setImeOptions(sample.getImeOptions() | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        sample.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sample.setMinLines(2);
        sample.setSaveEnabled(false);
        test.addView(sample);
        addButton(verify, "打开系统输入法选择器", false,
                () -> getSystemService(InputMethodManager.class).showInputMethodPicker());

        if (state != null) {
            enabled.setChecked(state.getBoolean("enabled"));
            diagnostics.setChecked(state.getBoolean("diagnostics"));
            previewAutoStart.setChecked(state.getBoolean("previewAutoStart"));
        }
        displayStatus();
    }

    @SuppressWarnings("deprecation")
    private void openPreferences() {
        try {
            preferences = getSharedPreferences(BridgeConfig.FILE, MODE_WORLD_READABLE);
            preferencesShared = true;
        } catch (SecurityException unavailable) {
            preferences = getSharedPreferences(BridgeConfig.FILE, MODE_PRIVATE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        previewActive = true;
        if (sample.hasFocus()) {
            updatePreview(true);
            getSystemService(InputMethodManager.class).restartInput(sample);
        }
        List<String> labels = new ArrayList<>();
        labels.add(PICKER_LABEL);
        targets.clear();
        for (InputMethodInfo info : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) {
            if (!BridgeConfig.SAMSUNG.equals(info.getPackageName())) {
                targets.add(info);
                labels.add(info.loadLabel(getPackageManager()).toString());
            }
        }
        targetField.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, labels));
        displayTarget();
        displayStatus();
    }

    @Override
    protected void onPause() {
        previewActive = false;
        updatePreview(false);
        super.onPause();
    }

    private void updatePreview(boolean focused) {
        String option = previewActive && focused ? PreviewEditor.newOption() : null;
        sample.setPrivateImeOptions(option);
        DictationProvider.setPreviewEditor(PreviewEditor.key(getPackageName(), sample.getId(),
                sample.getInputType(), option));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putString("target", selectedTarget);
        state.putString("selector", selector.getText().toString());
        state.putString("targetMic", targetMic.getText().toString());
        state.putBoolean("enabled", enabled.isChecked());
        state.putBoolean("diagnostics", diagnostics.isChecked());
        state.putBoolean("previewAutoStart", previewAutoStart.isChecked());
        super.onSaveInstanceState(state);
    }

    private InputMethodInfo findTarget(String id) {
        for (InputMethodInfo info : targets) {
            if (info.getId().equals(id)) {
                return info;
            }
        }
        return null;
    }

    private void displayTarget() {
        InputMethodInfo info = findTarget(selectedTarget);
        if (BridgeConfig.PICKER.equals(selectedTarget)) {
            targetField.setText(PICKER_LABEL, false);
            targetDetails.setText("点三星麦克风时可临时选择键盘。");
        } else if (info != null) {
            targetField.setText(info.loadLabel(getPackageManager()), false);
            targetDetails.setText(info.getId());
        } else if (targets.isEmpty()) {
            targetField.setText("", false);
            targetDetails.setText("暂无可用目标，请先到系统设置中启用其他键盘。");
        } else if (!selectedTarget.isEmpty()) {
            targetField.setText("", false);
            targetDetails.setText("之前选择的键盘当前不可用。");
        } else {
            targetField.setText("", false);
            targetDetails.setText("");
        }
        targetDetails.setVisibility(targetDetails.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private void displayStatus() {
        String storedTarget = preferences.getString(BridgeConfig.TARGET, "");
        if (!preferencesShared) {
            status.setText("配置尚未连接 LSPosed。启用模块、勾选三星键盘作用域，然后重开此应用。");
        } else if (!preferences.getBoolean(BridgeConfig.ENABLED, true)) {
            status.setText("已暂停接管。三星继续使用自身的语音功能。");
        } else if (!BridgeConfig.canAttempt(true, storedTarget, preferences.getString(BridgeConfig.SELECTOR, ""))
                || (!BridgeConfig.PICKER.equals(storedTarget) && findTarget(storedTarget) == null)) {
            status.setText("待配置。选择目标输入法并填写三星麦克风按钮匹配方式。");
        } else {
            status.setText("切换配置已保存。可在试写区检查三星语音入口。");
        }
    }

    private void save() {
        String match = selector.getText().toString().trim();
        selectorField.setError(null);
        if (!BridgeConfig.validSelector(match)) {
            selectorField.setError("请输入完整的资源名称或无障碍描述。");
            return;
        }
        DictationProvider.cancelPending();
        if (preferences.edit().putString(BridgeConfig.TARGET, selectedTarget)
                .putString(BridgeConfig.SELECTOR, match)
                .putString(BridgeConfig.TARGET_MIC, BridgeConfig.imePackage(selectedTarget).isEmpty()
                        ? "" : targetMic.getText().toString().trim())
                .putBoolean(BridgeConfig.PREVIEW_AUTO_START, previewAutoStart.isChecked())
                .putBoolean(BridgeConfig.ENABLED, enabled.isChecked())
                .putBoolean(BridgeConfig.DIAGNOSTICS, diagnostics.isChecked()).commit()) {
            DictationProvider.cancelPending();
            displayStatus();
            notifyUser(preferencesShared ? "设置已保存。" : "设置已保存。启用 LSPosed 模块后请重开应用并再次保存。");
        } else {
            notifyUser("保存失败，请重试。");
        }
    }

    private void pause() {
        DictationProvider.cancelPending();
        if (preferences.edit().putBoolean(BridgeConfig.ENABLED, false).commit()) {
            DictationProvider.cancelPending();
            enabled.setChecked(false);
            displayStatus();
            notifyUser("接管已暂停。");
        } else {
            notifyUser("暂停失败，请重试。");
        }
    }

    private View createScreen() {
        screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("SamGlass · 星璃");
        screen.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(64)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(8), dp(16), dp(24));
        content.setFocusableInTouchMode(true);
        scroll.addView(content);
        return screen;
    }

    private LinearLayout addCard(String heading) {
        MaterialCardView card = new MaterialCardView(this, null,
                com.google.android.material.R.attr.materialCardViewOutlinedStyle);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        content.addView(card, params);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.addView(body);
        TextView title = addText(body, heading, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        ViewCompat.setAccessibilityHeading(title, true);
        return body;
    }

    private TextView addText(LinearLayout parent, String text, int appearance) {
        TextView view = new TextView(this);
        view.setTextAppearance(appearance);
        view.setText(text);
        addSpaced(parent, view);
        return view;
    }

    private MaterialSwitch addSwitch(LinearLayout parent, String label, boolean checked) {
        MaterialSwitch control = new MaterialSwitch(this);
        control.setMinHeight(dp(48));
        control.setText(label);
        control.setChecked(checked);
        addSpaced(parent, control);
        return control;
    }

    private void addButton(LinearLayout parent, String title, boolean primary, Runnable action) {
        MaterialButton button = new MaterialButton(this, null, primary
                ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(title);
        button.setMinHeight(dp(48));
        button.setOnClickListener(view -> action.run());
        addSpaced(parent, button);
    }

    private TextInputLayout addField(LinearLayout parent, String hint, String help, int mode) {
        TextInputLayout field = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        field.setHint(hint);
        field.setHelperText(help);
        field.setEndIconMode(mode);
        addSpaced(parent, field);
        return field;
    }

    private void addSpaced(LinearLayout parent, View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(6);
        parent.addView(view, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void notifyUser(String message) {
        Snackbar.make(screen, message, Snackbar.LENGTH_LONG).show();
    }
}
