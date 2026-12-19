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
import android.view.Gravity;
import android.graphics.drawable.GradientDrawable;
import com.google.android.material.color.MaterialColors;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends AppCompatActivity {
    private static final String PICKER_LABEL = "每次询问";

    private SharedPreferences preferences;

    private LinearLayout screen;
    private LinearLayout content;
    private PreferenceRow targetRow, speechRow, speechOptions;
    private SpeechSettings speechSettings;
    private KeyboardPicker pickerSheet;
    private TextView status;
    private TextInputLayout selectorField;
    private TextInputEditText selector;
    private TextInputEditText targetMic;
    private MaterialSwitch enabled;
    private LinearLayout advanced;
    private LinearLayout backSettings;
    private LinearLayout returnOptions, delayOptions;
    private MaterialSwitch autoReturn, keepOpen, alwaysChatterfly;
    private TextView returnHint;
    private View grantReturn;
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
        preferences = getSharedPreferences(BridgeConfig.FILE, MODE_PRIVATE);
        selectedTarget = state == null
                ? preferences.getString(BridgeConfig.TARGET, "") : state.getString("target", "");
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
            getWindow().setNavigationBarContrastEnforced(false);
        }
        setContentView(createScreen());

        config = ModuleConfig.prefs(this);
        home();
        features();
        content = sections[3];
        LinearLayout routing = addCard("语音输入替换");
        enabled = addSwitch(routing, "替换三星语音输入", !selectedTarget.isEmpty()
                && preferences.getBoolean(BridgeConfig.ENABLED, true));
        status = addText(routing, "", BODY);
        ViewCompat.setAccessibilityLiveRegion(status, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        speechSettings = new SpeechSettings(this, this::refreshStatus, () -> enabled.setChecked(false));
        speechRow = new PreferenceRow(this, "语音输入方式", R.drawable.nav_mic, R.drawable.ic_down);
        speechRow.setOnClickListener(v -> speechSettings.select());
        routing.addView(speechRow);
        speechOptions = new PreferenceRow(this, "识别设置", R.drawable.ic_settings, R.drawable.ic_arrow);
        speechOptions.setOnClickListener(v -> speechSettings.configure(speechSettings.mode()));
        routing.addView(speechOptions);
        targetRow = new PreferenceRow(this, PICKER_LABEL, R.drawable.ic_select, R.drawable.ic_down);
        targetRow.setId(R.id.keyboard_choice);
        targetRow.setOnClickListener(v -> openKeyboardPicker());
        targetRow.highlight(true);
        targetRow.setMinimumHeight(dp(68));
        addSpaced(routing, targetRow);

        createReturnSettings(routing);
        LinearLayout verify = addCard("听写试用");
        TextInputLayout test = addField(verify, "试写区", "点这里唤起三星键盘，再长按带麦克风图标的空格键。",
                TextInputLayout.END_ICON_CLEAR_TEXT);
        sample = new TextInputEditText(test.getContext());
        sample.setId(View.generateViewId());
        sample.setOnFocusChangeListener((view, focused) -> updatePreview(focused));
        sample.setImeOptions(sample.getImeOptions() | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        sample.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sample.setMinLines(2);
        sample.setSaveEnabled(false);
        test.addView(sample);
        addButton(verify, "选择键盘或切回三星", false,
                () -> getSystemService(InputMethodManager.class).showInputMethodPicker());

        LinearLayout trigger = addCard("高级设置");
        PreferenceRow more = new PreferenceRow(this, "手动匹配与实验功能", R.drawable.ic_settings, R.drawable.ic_down);
        trigger.addView(more);
        advanced = new LinearLayout(this);
        advanced.setOrientation(LinearLayout.VERTICAL);
        trigger.addView(advanced);
        advanced.setVisibility(state != null && state.getBoolean("more") ? View.VISIBLE : View.GONE);
        more.end.setRotation(advanced.getVisibility() == View.VISIBLE ? 180 : 0);
        more.setOnClickListener(v -> {
            boolean expand = advanced.getVisibility() != View.VISIBLE;
            advanced.setVisibility(expand ? View.VISIBLE : View.GONE);
            more.end.animate().rotation(expand ? 180 : 0).setDuration(150);
        });
        trigger = advanced;
        selectorField = addField(trigger, "三星语音按钮（选填）",
                "留空自动识别。填写完整资源 ID 或无障碍描述会替代自动识别。", TextInputLayout.END_ICON_CLEAR_TEXT);
        selector = new TextInputEditText(selectorField.getContext());
        selector.setSingleLine();
        selector.setText(state == null ? preferences.getString(BridgeConfig.SELECTOR, "")
                : state.getString("selector", ""));
        selectorField.addView(selector);
        diagnostics = addSwitch(trigger, "记录按钮资源 ID", preferences.getBoolean(BridgeConfig.DIAGNOSTICS, false));
        addText(trigger, "在 logcat 日志中查找 SamGlass；仅记录按钮资源名。",
                com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);


        LinearLayout automation = advanced;
        previewAutoStart = addSwitch(automation, "仅在本页试写区自动听写（实验）",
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
        addButton(automation, "保存高级设置", false, this::save);

        if (state != null) {
            enabled.setChecked(state.getBoolean("enabled"));
            diagnostics.setChecked(state.getBoolean("diagnostics"));
            previewAutoStart.setChecked(state.getBoolean("previewAutoStart"));
        }
        enabled.setOnCheckedChangeListener((button, checked) -> saveRouting(false));
        navigation.setSelectedItemId(pageIds[state == null ? 0 : state.getInt("page", 0)]);
        if (state != null) {
            for (int i = 0; i < scrolls.length; i++) {
                int index = i;
                scrolls[i].post(() -> scrolls[index].scrollTo(0, state.getInt("scroll" + index)));
            }
        }
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ((App) getApplication()).refreshScope();
        refreshStatus();
        probe();
        previewActive = true;
        if (sample.hasFocus()) {
            updatePreview(true);
            getSystemService(InputMethodManager.class).restartInput(sample);
        }
        targets.clear();
        for (InputMethodInfo info : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) {
            if (!BridgeConfig.SAMSUNG.equals(info.getPackageName())) {
                targets.add(info);
            }
        }
        if (selectedTarget.isEmpty()) {
            selectedTarget = BridgeConfig.PICKER;
            for (InputMethodInfo info : targets) {
                if (info.getPackageName().equals(ReturnSession.CHATTERFLY)) selectedTarget = info.getId();
            }
        }
        displayTarget();
        refreshStatus();
    }

    @Override
    protected void onPause() {
        PreviewRequest.cancel();
        if (wordDialog != null) wordDialog.dismiss();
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
        state.putInt("page", page);
        for (int i = 0; i < scrolls.length; i++) state.putInt("scroll" + i, scrolls[i].getScrollY());
        state.putBoolean("more", advanced.getVisibility() == View.VISIBLE);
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

    private void openKeyboardPicker() {
        if (pickerSheet != null && pickerSheet.isShowing()) return;
        pickerSheet = new KeyboardPicker(this, targets, selectedTarget, choice -> {
            if (!selectedTarget.equals(choice)) {
                selectedTarget = choice;
                targetMic.setText("");
                previewAutoStart.setChecked(false);
                saveRouting(true);
            }
            displayTarget();
        }, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (ActivityNotFoundException missing) {
                notifyUser("系统未提供键盘设置页面。");
            }
        });
        pickerSheet.setOnDismissListener(d -> pickerSheet = null);
        pickerSheet.show();
    }

    private void displayTarget() {
        InputMethodInfo info = findTarget(selectedTarget);
        targetRow.symbol(R.drawable.ic_select);
        if (BridgeConfig.PICKER.equals(selectedTarget)) {
            targetRow.title.setText(PICKER_LABEL);
            targetRow.summary("打开系统输入法选择器");
        } else if (info != null) {
            targetRow.title.setText(info.loadLabel(getPackageManager()));
            targetRow.summary("目标输入法");
            android.graphics.drawable.Drawable icon = info.loadIcon(getPackageManager());
            if (icon != null) targetRow.appIcon(icon);
        } else {
            targetRow.title.setText("选择输入法");
            targetRow.summary("之前的键盘不可用，点此重新选择");
        }
    }

    private void createReturnSettings(LinearLayout parent) {
        backSettings = new LinearLayout(this);
        backSettings.setOrientation(LinearLayout.VERTICAL);
        parent.addView(backSettings);
        com.google.android.material.divider.MaterialDivider divider =
                new com.google.android.material.divider.MaterialDivider(this);
        LinearLayout.LayoutParams dividerLayout = new LinearLayout.LayoutParams(-1, -2);
        dividerLayout.setMargins(dp(4), dp(16), dp(4), dp(6));
        divider.setDividerColor(MaterialColors.getColor(parent, com.google.android.material.R.attr.colorSurfaceContainerHigh));
        backSettings.addView(divider, dividerLayout);
        autoReturn = addSwitch(backSettings, "自动切回三星键盘", preferences.getBoolean(ReturnSession.ENABLED, true));
        returnOptions = new LinearLayout(this);
        returnOptions.setOrientation(LinearLayout.VERTICAL);
        backSettings.addView(returnOptions);
        alwaysChatterfly = addSwitch(returnOptions, "每次收起 Chatterfly 都切回三星",
                preferences.getBoolean(ReturnSession.ALWAYS_CHATTERFLY, true));
        alwaysChatterfly.setOnCheckedChangeListener((v, checked) -> {
            preferences.edit().putBoolean(ReturnSession.ALWAYS_CHATTERFLY, checked).apply();
            displayStatus();
        });
        keepOpen = addSwitch(returnOptions, "无缝切换", preferences.getBoolean(ReturnSession.KEEP_OPEN, true));
        keepOpen.setOnCheckedChangeListener((v, checked) -> {
            preferences.edit().putBoolean(ReturnSession.KEEP_OPEN, checked).apply();
            displayStatus();
        });
        returnHint = addText(returnOptions, "", BODY);
        addButton(returnOptions, "授权目标输入法", false, () -> ((App) getApplication()).requestTargetScope(selectedTarget));
        grantReturn = returnOptions.getChildAt(returnOptions.getChildCount() - 1);
        delayOptions = new LinearLayout(this);
        delayOptions.setOrientation(LinearLayout.VERTICAL);
        returnOptions.addView(delayOptions);
        int delay = ReturnSession.delay(preferences.getInt(ReturnSession.DELAY, ReturnSession.DEFAULT_DELAY));
        TextView caption = addText(delayOptions, delayLabel(delay), BODY);
        com.google.android.material.slider.Slider slider = new com.google.android.material.slider.Slider(this);
        slider.setContentDescription("自动切回延迟");
        slider.setValueTo(ReturnSession.MAX_DELAY);
        slider.setStepSize(50);
        slider.setValue(delay);
        slider.setTickVisible(false);
        slider.setTrackHeight(dp(8));
        slider.setLabelFormatter(v -> Math.round(v) + " ms");
        slider.addOnChangeListener((s, value, user) -> {
            if (!user) return;
            caption.setText(delayLabel(Math.round(value)));
            preferences.edit().putInt(ReturnSession.DELAY, Math.round(value)).apply();
        });
        delayOptions.addView(slider);
        autoReturn.setOnCheckedChangeListener((v, checked) -> {
            preferences.edit().putBoolean(ReturnSession.ENABLED, checked).apply();
            displayStatus();
        });
    }

    private static String delayLabel(int ms) {
        return ms == 0 ? "切回时间  ·  立即" : "切回延迟  ·  " + ms + " 毫秒";
    }

    private void saveRouting(boolean targetChanged) {
        DictationProvider.cancelPending();
        SharedPreferences.Editor edit = preferences.edit()
                .putString(BridgeConfig.TARGET, selectedTarget)
                .putBoolean(BridgeConfig.ENABLED, enabled.isChecked());
        if (targetChanged) {
            edit.putString(BridgeConfig.TARGET_MIC, "").putBoolean(BridgeConfig.PREVIEW_AUTO_START, false);
        }
        edit.apply();
        refreshStatus();
    }

    private void displayStatus() {
        String speechMode = speechSettings.mode();
        boolean direct = !SpeechConfig.IME.equals(speechMode);
        speechRow.summary(SpeechConfig.label(speechMode));
        speechOptions.setVisibility(direct ? View.VISIBLE : View.GONE);
        speechOptions.summary(preferences.getInt("duration", 30) + " 秒 · "
                + (preferences.getBoolean("confirm", false) ? "确认后插入" : "识别后自动插入"));
        targetRow.setVisibility(direct ? View.GONE : View.VISIBLE);
        boolean fixedTarget = !direct && ReturnSession.supported(selectedTarget);
        backSettings.setVisibility(fixedTarget ? View.VISIBLE : View.GONE);
        returnOptions.setVisibility(autoReturn.isChecked() ? View.VISIBLE : View.GONE);
        delayOptions.setVisibility(keepOpen.isChecked() ? View.GONE : View.VISIBLE);
        String targetPackage = BridgeConfig.imePackage(selectedTarget);
        boolean chatterfly = ReturnSession.CHATTERFLY.equals(targetPackage);
        alwaysChatterfly.setVisibility(chatterfly ? View.VISIBLE : View.GONE);
        boolean granted = App.grantedScope.contains(targetPackage);
        grantReturn.setVisibility(granted ? View.GONE : View.VISIBLE);
        returnHint.setText(granted
                ? (keepOpen.isChecked() ? "返回时保持键盘展开，继续在原处打字。"
                        : "按返回后键盘收起，下次输入使用三星键盘。")
                : "请在 LSPosed 中授权目标输入法并重启它。");
        if (chatterfly && alwaysChatterfly.isChecked()) {
            returnHint.append("手动切到 Chatterfly 后收起键盘也会切回三星。");
        }
        if (!enabled.isChecked()) {
            status.setText("开启后，长按空格使用下方选定的语音输入方式。");
        } else if (!App.connected) {
            status.setText("请在 LSPosed 中启用 SamGlass，并勾选三星键盘。");
        } else if (direct) {
            status.setText("长按空格开始听写，点完成后在原输入框插入文字。");
        } else if (!BridgeConfig.PICKER.equals(selectedTarget) && findTarget(selectedTarget) == null) {
            status.setText("目标键盘未启用，暂时保留三星语音。请重新选择。");
        } else if (!preferences.getString(BridgeConfig.SELECTOR, "").isEmpty()) {
            status.setText("正在使用手动指定的按钮。清空高级设置中的按钮并保存即可恢复自动识别。");
        } else if (config.getBoolean("voiceSpace", false)) {
            status.setText("长按三星键盘的空格键即可切换。");
        } else {
            status.setText("点三星键盘工具栏的语音输入按钮。当前未检测到长按空格快捷方式。");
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
            refreshStatus();
            notifyUser(App.connected ? "设置已保存。" : "设置已保存。启用 LSPosed 模块后请重开应用并再次保存。");
        } else {
            notifyUser("保存失败，请重试。");
        }
    }

    private TextInputEditText homeInput;
    private int lastImeHeight;
    private String visibleIme;
    private Runnable pendingCollapse;

    // Android reports a transient zero IME inset while swapping window tokens.
    // Keep the editor and navigation stable until the incoming IME supplies its size.
    private void applyKeyboardInsets(int height, int bottom) {
        if (height == 0 && lastImeHeight > 0 && homeInput != null && homeInput.hasFocus()) {
            homeInput.clearFocus();
        }
        lastImeHeight = height;
        if (navigation != null) navigation.setVisibility(height > 0 ? View.GONE : View.VISIBLE);
        screen.setPadding(screen.getPaddingLeft(), screen.getPaddingTop(), screen.getPaddingRight(),
                height > 0 ? 0 : bottom);
        for (ImeScrollView scroll : scrolls) {
            if (scroll != null) scroll.setImeInset(height);
        }
    }

    private void updateKeyboardInsets(int height, int bottom) {
        if (pendingCollapse != null) screen.removeCallbacks(pendingCollapse);
        pendingCollapse = null;
        if (height > 0) {
            visibleIme = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        } else if (lastImeHeight > 0 && preferences.getBoolean(ReturnSession.KEEP_OPEN, true)
                && preferences.getBoolean(ReturnSession.ENABLED, true)
                && preferences.getBoolean(BridgeConfig.ENABLED, false)
                && ReturnSession.supported(preferences.getString(BridgeConfig.TARGET, ""))) {
            String active = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ReturnSession.isHandoff(visibleIme, active)) {
                pendingCollapse = () -> {
                    pendingCollapse = null;
                    applyKeyboardInsets(0, bottom);
                };
                screen.postDelayed(pendingCollapse, 350);
                return;
            }
        }
        applyKeyboardInsets(height, bottom);
    }

    private View createScreen() {
        android.widget.FrameLayout canvas = new android.widget.FrameLayout(this);
        screen = new LinearLayout(this);
        screen.setBackgroundColor(MaterialColors.getColor(screen, com.google.android.material.R.attr.colorSurfaceContainerLow));
        canvas.addView(screen);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            canvas.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                int ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                screen.setPadding(bars.left, bars.top, bars.right, screen.getPaddingBottom());
                updateKeyboardInsets(ime, bars.bottom);
                return android.view.WindowInsets.CONSUMED;
            });
        }
        screen.setOrientation(LinearLayout.VERTICAL);
        toolbar = new MaterialToolbar(this);
        toolbar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        toolbar.setTitleTextAppearance(this, com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
        toolbar.setTitleMarginStart(dp(6));
        screen.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(68)));
        android.widget.FrameLayout pages = new android.widget.FrameLayout(this);
        screen.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        navigation = new com.google.android.material.bottomnavigation.BottomNavigationView(this);
        navigation.setId(R.id.main_navigation);
        navigation.setLabelVisibilityMode(com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_LABELED);
        navigation.setItemHorizontalTranslationEnabled(false);
        int[] icons = {R.drawable.nav_home, R.drawable.nav_glass, R.drawable.nav_book, R.drawable.nav_mic};
        for (int i = 0; i < tabs.length; i++) {
            navigation.getMenu().add(0, pageIds[i], i, tabs[i]).setIcon(icons[i]);
            ImeScrollView scroll = new ImeScrollView(this);
            scroll.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            pages.addView(scroll);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(16), dp(6), dp(16), dp(24));
            body.setFocusableInTouchMode(true);
            scroll.addView(body);
            sections[i] = body;
            scrolls[i] = scroll;
        }
        navigation.setOnItemSelectedListener(item -> {
            int index = item.getOrder();
            if (index != page) {
                getSystemService(InputMethodManager.class).hideSoftInputFromWindow(screen.getWindowToken(), 0);
                scrolls[page].clearFocus();
                scrolls[page].setVisibility(View.GONE);
            }
            page = index;
            scrolls[page].setVisibility(View.VISIBLE);
            if (refreshButton != null) refreshButton.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
            toolbar.setTitle(page == 0 ? "SamGlass" : tabs[page]);
            return true;
        });
        screen.addView(navigation);
        return canvas;
    }

    private final int[] pageIds = {R.id.page_home, R.id.page_glass, R.id.page_dictionary, R.id.page_voice};
    private final String[] tabs = {"首页", "美化", "词库", "语音输入"};
    private final ImeScrollView[] scrolls = new ImeScrollView[4];
    private final LinearLayout[] sections = new LinearLayout[4];
    private com.google.android.material.bottomnavigation.BottomNavigationView navigation;
    private MaterialToolbar toolbar;
    private MaterialButton refreshButton;
    private TextView connection;
    private final PreferenceRow[] shortcuts = new PreferenceRow[3];
    private int page;

    private String version(String pkg) {
        try {
            return getPackageManager().getPackageInfo(pkg, 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "未检测到";
        }
    }

    private void home() {
        content = sections[0];
        LinearLayout hero = addCard("星璃  ·  " + version(getPackageName()));
        MaterialCardView panel = (MaterialCardView) hero.getParent();
        panel.setCardBackgroundColor(com.google.android.material.color.MaterialColors.getColor(
                panel, com.google.android.material.R.attr.colorSecondaryContainer));
        panel.setStrokeWidth(0);
        panel.setRadius(dp(26));
        LinearLayout banner = new LinearLayout(this);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(banner);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        banner.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        connection = addText(info, "", com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
        framework = addText(info, "", BODY);
        int ink = MaterialColors.getColor(hero, com.google.android.material.R.attr.colorOnSecondaryContainer);
        connection.setTextColor(ink);
        framework.setTextColor(ink);
        android.widget.ImageView mark = new android.widget.ImageView(this);
        mark.setImageResource(R.drawable.ic_starboard);
        mark.setImageTintList(android.content.res.ColorStateList.valueOf(
                MaterialColors.getColor(hero, com.google.android.material.R.attr.colorPrimary)));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (getResources().getConfiguration().fontScale <= 1.35f) banner.addView(mark, dp(76), dp(68));
        MaterialButton refresh = new MaterialButton(this, null, com.google.android.material.R.attr.materialIconButtonStyle);
        refresh.setIconResource(R.drawable.ic_refresh);
        refresh.setContentDescription("刷新连接");
        refresh.setOnClickListener(v -> probe());
        toolbar.addView(refresh, new androidx.appcompat.widget.Toolbar.LayoutParams(dp(48), dp(48),
                Gravity.END | Gravity.CENTER_VERTICAL));
        refreshButton = refresh;
        LinearLayout overview = addCard("功能状态");
        int[] icons = {R.drawable.nav_glass, R.drawable.nav_book, R.drawable.nav_mic};
        String[] names = {"键盘美化", "词库调整", "语音输入"};
        for (int i = 0; i < shortcuts.length; i++) {
            int tab = pageIds[i + 1];
            PreferenceRow row = new PreferenceRow(this, names[i], icons[i], R.drawable.ic_arrow);
            row.setOnClickListener(v -> navigation.setSelectedItemId(tab));
            shortcuts[i] = row;
            overview.addView(row);
        }
        LinearLayout inline = new LinearLayout(this);
        inline.setOrientation(LinearLayout.VERTICAL);
        overview.addView(inline);
        homeInput = previewField(inline, "首页试写");
        homeInput.setId(R.id.home_preview);
        inline.setVisibility(View.GONE);
        MaterialButton preview = addButton(overview, "打开键盘预览", true, () -> {
            inline.setVisibility(View.VISIBLE);
            homeInput.post(() -> {
                if (page == 0 && homeInput.requestFocusFromTouch()) {
                    getSystemService(InputMethodManager.class).showSoftInput(homeInput, 0);
                }
            });
        });
        homeInput.setOnFocusChangeListener((v, focused) -> {
            preview.setVisibility(focused ? View.GONE : View.VISIBLE);
            if (!focused) inline.setVisibility(View.GONE);
        });
        LinearLayout device = addCard("运行环境");
        PreferenceRow appInfo = new PreferenceRow(this, "三星键盘应用信息", R.drawable.ic_keyboard, R.drawable.ic_arrow);
        appInfo.summary(version(BridgeConfig.SAMSUNG));
        appInfo.setOnClickListener(v -> {
            try {
                startActivity(SamsungPages.appInfo());
            } catch (ActivityNotFoundException | SecurityException missing) {
                notifyUser("无法打开三星键盘应用信息");
            }
        });
        device.addView(appInfo);
        PreferenceRow about = new PreferenceRow(this, "设备与应用信息", R.drawable.ic_phone, R.drawable.ic_arrow);
        about.summary(android.os.Build.MODEL + "  ·  Android " + android.os.Build.VERSION.RELEASE);
        about.setOnClickListener(v -> showEnvironment());
        device.addView(about);
    }

    private void showEnvironment() {
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(24), dp(8), dp(24), dp(12));
        property(info, "设备型号", android.os.Build.MODEL);
        property(info, "Android 版本", android.os.Build.VERSION.RELEASE + "  ·  API " + android.os.Build.VERSION.SDK_INT);
        property(info, "三星键盘", version(BridgeConfig.SAMSUNG));
        property(info, "SamGlass", version(getPackageName()));
        addText(info, "应用包名", com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
        addText(info, getPackageName(), BODY).setTextIsSelectable(true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(info);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("设备与应用信息").setView(scroll).setPositiveButton("完成", null).show();
    }

    private TextView property(LinearLayout parent, String name, String value) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(38));
        TextView label = new TextView(this);
        label.setTextAppearance(BODY);
        label.setText(name);
        line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        TextView field = new TextView(this);
        field.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
        field.setTextColor(MaterialColors.getColor(parent, com.google.android.material.R.attr.colorPrimary));
        field.setText(value);
        line.addView(field);
        parent.addView(line);
        return field;
    }

    private void probe() {
        config.edit().putLong("probe", android.os.SystemClock.elapsedRealtimeNanos()).apply();
        ModuleConfig.changed(this);
    }

    private LinearLayout addCard(String heading) {
        MaterialCardView card = new MaterialCardView(this, null,
                com.google.android.material.R.attr.materialCardViewOutlinedStyle);
        card.setRadius(dp(22));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainerLowest));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(14);
        content.addView(card, params);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(12), dp(18), dp(16));
        card.addView(body);
        TextView title = addText(body, heading, com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
        title.setTextColor(MaterialColors.getColor(card, com.google.android.material.R.attr.colorPrimary));
        ViewCompat.setAccessibilityHeading(title, true);
        return body;
    }

    private TextView addText(LinearLayout parent, String text, int appearance) {
        TextView view = new TextView(this);
        view.setTextAppearance(appearance);
        if (appearance == BODY || appearance == com.google.android.material.R.style.TextAppearance_Material3_BodySmall) {
            view.setTextColor(MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurfaceVariant));
        }
        view.setText(text);
        addSpaced(parent, view);
        return view;
    }

    private MaterialSwitch addSwitch(LinearLayout parent, String label, boolean checked) {
        MaterialSwitch control = new MaterialSwitch(this);
        control.setMinHeight(dp(52));
        control.setTextSize(16);
        control.setSwitchPadding(dp(12));
        control.setText(label);
        control.setChecked(checked);
        addSpaced(parent, control);
        return control;
    }

    private MaterialButton addButton(LinearLayout parent, String title, boolean primary, Runnable action) {
        MaterialButton button = new MaterialButton(this, null, primary
                ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        if (!primary) button.setStrokeWidth(0);
        button.setText(title);
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setMinHeight(dp(48));
        if (primary) button.setIconResource(title.contains("导入") ? R.drawable.ic_plus : R.drawable.ic_keyboard);
        if (title.startsWith("刷新")) button.setIconResource(R.drawable.ic_refresh);
        if (title.startsWith("选择键盘")) button.setIconResource(R.drawable.ic_keyboard);
        button.setOnClickListener(view -> action.run());
        addSpaced(parent, button);
        return button;
    }

    private TextInputLayout addField(LinearLayout parent, String hint, String help, int mode) {
        TextInputLayout field = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputStyle);
        field.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
        field.setBoxStrokeWidth(0);
        field.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_FILLED);
        field.setBoxBackgroundColor(MaterialColors.getColor(parent,
                com.google.android.material.R.attr.colorSurfaceContainer));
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
    private static final int BODY = com.google.android.material.R.style.TextAppearance_Material3_BodyMedium;
    private TextView framework, effect, dictState, learned;
    private LinearLayout rows;
    private SharedPreferences config;
    private DictionaryStore dictionaries;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> {
        if ("system".equals(key) || "items".equals(key) || "original".equals(key) || "missing".equals(key) || "empty".equals(key)) renderDictionaries();
        refreshStatus();
    };
    private final androidx.activity.result.ActivityResultLauncher<String[]> picker =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri == null) return;
                        new Thread(() -> {
                            try {
                                String name = dictionaries.readName(uri);
                                java.io.File temp = dictionaries.copy(uri);
                                runOnUiThread(() -> {
                                    try {
                                        dictionaries.add(temp, name);
                                    } catch (Exception error) {
                                        temp.delete();
                                        notifyUser(error.getMessage());
                                    }
                                });
                            } catch (Exception error) {
                                runOnUiThread(() -> notifyUser("导入失败 · " + error.getMessage()));
                            }
                        }, "SamGlass-import").start();
                    });

    private void features() {
        content = sections[1];
        dictionaries = new DictionaryStore(this);
        LinearLayout master = addCard("玻璃键盘");
        toggle(master, "键盘美化", "glass", false);
        effect = addText(master, "", BODY);
        previewField(master, "点此预览键盘");
        LinearLayout glass = addCard("按键");
        MaterialSwitch stroke = addSwitch(glass, "按键玻璃描边", config.getBoolean("stroke", true));
        LinearLayout lighting = new LinearLayout(this);
        lighting.setOrientation(LinearLayout.VERTICAL);
        glass.addView(lighting);
        int strength = ModuleConfig.appearance(config).getInt("edgeStrength");
        slider(lighting, "描边强度", "edgeStrength", 100, strength, "%");
        lighting.setVisibility(stroke.isChecked() ? View.VISIBLE : View.GONE);
        stroke.setOnCheckedChangeListener((v, checked) -> {
            lighting.setVisibility(checked ? View.VISIBLE : View.GONE);
            config.edit().putBoolean("stroke", checked).apply();
            ModuleConfig.changed(this);
        });
        sliders(glass, 2, 3);
        LinearLayout backdrop = addCard("背景");
        MaterialSwitch joined = addSwitch(backdrop, "统一三段背景", config.getBoolean("joined", true));
        addText(backdrop, "顶部和底部跟随键盘。相邻圆角设为 0 可无缝连接。", BODY);
        sliders(backdrop, 0, 2);
        new CornerPanel(addCard("圆角"), config);
        LinearLayout top = barCard("顶部工具栏与候选栏", "top", 4);
        LinearLayout bottom = barCard("底部导航栏", "bottom", 7);
        top.setVisibility(joined.isChecked() ? View.GONE : View.VISIBLE);
        bottom.setVisibility(top.getVisibility());
        joined.setOnCheckedChangeListener((v, checked) -> {
            top.setVisibility(checked ? View.GONE : View.VISIBLE);
            bottom.setVisibility(top.getVisibility());
            config.edit().putBoolean("joined", checked).apply();
            ModuleConfig.changed(this);
        });
        content = sections[2];
        LinearLayout personal = addCard("本机学习词库");
        learned = addText(personal, "", BODY);
        addText(personal, "这里仅显示文件信息，不统计个人输入次数。", BODY);
        addButton(personal, "刷新词库信息", false, this::probe);
        LinearLayout dict = addCard("搜狗细胞词库");
        toggle(dict, "启用词库调整", "dictionary", false);
        dictState = addText(dict, "", BODY);
        addButton(dict, "导入 .scel 词库", true, () -> picker.launch(new String[]{"*/*"}));

        previewField(dict, "试写并检查候选词");
        LinearLayout list = addCard("词库列表");
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        list.addView(rows);
        LinearLayout controls = addCard("管理");
        PreferenceRow recompile = new PreferenceRow(this, "重新编译词库", R.drawable.ic_refresh, R.drawable.ic_arrow);
        recompile.setOnClickListener(v -> dictionaries.save(config.edit()));
        controls.addView(recompile);
        PreferenceRow systemDict = new PreferenceRow(this, "三星键盘词库", R.drawable.nav_book, R.drawable.ic_arrow);
        systemDict.summary("打开三星键盘的细胞词库管理");
        systemDict.setOnClickListener(v -> {
            if (!SamsungPages.open(this)) {
                probe();
                notifyUser("请先唤起一次三星键盘，再打开词库。部分版本没有此页面。");
            }
        });
        controls.addView(systemDict);
        renderDictionaries();
        config.registerOnSharedPreferenceChangeListener(listener);
    }

    private LinearLayout barCard(String title, String key, int start) {
        LinearLayout card = addCard(title);
        toggle(card, "美化" + title, key, true);
        LinearLayout independent = new LinearLayout(this);
        independent.setOrientation(LinearLayout.VERTICAL);
        card.addView(independent);
        sliders(independent, start, start + 2);

        return independent;
    }

    private void sliders(LinearLayout glass, int from, int to) {
        String[] titles = {"模糊强度", "背景不透明度", "按键不透明度", "键盘与弹窗圆角",
                "顶部模糊强度", "顶部不透明度", "顶部圆角", "底部模糊强度", "底部不透明度", "底部圆角"};
        Bundle current = ModuleConfig.read(this);
        for (int i = from; i < to; i++) {
            String key = ModuleConfig.KEYS[i];
            int max = ModuleConfig.MAX[i];
            slider(glass, titles[i], key, max, current.getInt(key), max == 255 ? "%" : "");
        }
    }

    private void slider(LinearLayout glass, String title, String key, int max, int stored, String unit) {
        int limit = Math.min(max, 100);
        int value = Math.round(stored * (float) limit / max);
        TextView caption = property(glass, title, value + unit);
        GradientDrawable badge = new GradientDrawable();
        badge.setCornerRadius(dp(10));
        badge.setColor(MaterialColors.getColor(glass, com.google.android.material.R.attr.colorSecondaryContainer));
        caption.setBackground(badge);
        caption.setTextColor(MaterialColors.getColor(glass, com.google.android.material.R.attr.colorOnSecondaryContainer));
        caption.setPadding(dp(10), dp(3), dp(10), dp(3));
        com.google.android.material.slider.Slider slider = new com.google.android.material.slider.Slider(this);
        slider.setValueTo(limit);
        slider.setStepSize(1);
        slider.setTickVisible(false);
        slider.setTrackHeight(dp(8));
        slider.setValue(value);
        slider.setContentDescription(title);
        slider.addOnChangeListener((s, v, user) -> {
            if (!user) return;
            caption.setText(Math.round(v) + unit);
            config.edit().putInt(key, Math.round(v * max / limit)).apply();
            ModuleConfig.changed(this);
        });
        glass.addView(slider);
    }


    private TextInputEditText previewField(LinearLayout parent, String title) {
        TextInputLayout field = addField(parent, title, null, TextInputLayout.END_ICON_CLEAR_TEXT);
        TextInputEditText editor = new TextInputEditText(field.getContext());
        editor.setSaveEnabled(false);
        editor.setSingleLine();
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.addView(editor);
        return editor;
    }

    private void refreshStatus() {
        boolean live = config.getLong("probe", -1) == config.getLong("reply", -2);
        connection.setText(live ? "键盘已连接" : App.connected ? "已授权，等待键盘" : "等待模块激活");
        framework.setText(config.getString("framework", "等待 LSPosed 连接").replace(" · 三星键盘已授权", live ? "" : " · 已授权"));
        shortcuts[0].summary(config.getBoolean("glass", false)
                ? "已开启  ·  模糊 " + config.getInt("blur", 48) : "已关闭");
        shortcuts[1].summary(config.getBoolean("dictionary", false) ? "已开启" : "已关闭");
        InputMethodInfo chosen = findTarget(selectedTarget);
        shortcuts[2].summary(!enabled.isChecked() ? "使用三星默认"
                : !SpeechConfig.IME.equals(speechSettings.mode()) ? SpeechConfig.label(speechSettings.mode())
                : BridgeConfig.PICKER.equals(selectedTarget)
                ? PICKER_LABEL : chosen == null ? "目标不可用" : chosen.loadLabel(getPackageManager()));
        effect.setText(config.getString("effectStatus", "打开三星键盘以检查效果")
                .replace("已请求三星 SemBlurInfo", "三星原生模糊")
                .replace("Android BackgroundBlurDrawable", "系统窗口模糊"));
        learned.setText(config.getString("learned", "等待三星键盘连接"));
        dictState.setText(config.getString("dictStatus", "打开三星键盘以读取词库"));
        displayStatus();
    }

    private void toggle(LinearLayout parent, String title, String key, boolean def) {
        addSwitch(parent, title, config.getBoolean(key, def)).setOnCheckedChangeListener((button, checked) -> {
            SharedPreferences.Editor editor = config.edit().putBoolean(key, checked);
            if (key.equals("dictionary")) dictionaries.save(editor);
            else {
                editor.apply();
                ModuleConfig.changed(this);
            }
        });
    }

    private androidx.appcompat.app.AlertDialog wordDialog;

    private void showWords(String title, String text) {
        if (isFinishing() || isDestroyed() || !previewActive || page != 2) return;
        wordDialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(title).setMessage(text).setPositiveButton("关闭", null).create();
        if (wordDialog.getWindow() != null) wordDialog.getWindow().addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE);
        wordDialog.show();
    }

    private MaterialSwitch dictionaryRow(String title, boolean on, Runnable inspect) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        PreferenceRow row = new PreferenceRow(this, title, 0, 0);
        row.summary("查看词条");
        row.setOnClickListener(v -> inspect.run());
        line.addView(row, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setContentDescription("启用" + title);
        toggle.setChecked(on);
        line.addView(toggle, -2, dp(48));
        rows.addView(line);
        return toggle;
    }

    private void renderDictionaries() {
        rows.removeAllViews();
        try {
            org.json.JSONArray items = new org.json.JSONArray(config.getString("items", "[]"));
            for (int i = 0; i < items.length(); i++) {
                int index = i;
                org.json.JSONObject item = items.getJSONObject(i);
                String name = item.getString("name");
                int id = item.getInt("id");
                MaterialSwitch sw = addSwitch(rows, name, item.getBoolean("enabled"));
                sw.setOnCheckedChangeListener((v, checked) -> {
                    try {
                        item.put("enabled", checked);
                        dictionaries.save(config.edit().putString("items", items.toString()));
                    } catch (org.json.JSONException error) { notifyUser("词库设置保存失败"); }
                });
                addButton(rows, "查看词条", false, () -> new Thread(() -> {
                    try {
                        String text = WordList.inspect(dictionaries.file(id));
                        runOnUiThread(() -> showWords(name, text));
                    } catch (java.io.IOException e) {
                        runOnUiThread(() -> notifyUser("无法预览此格式的词库"));
                    }
                }, "SamGlass-read").start());
                addButton(rows, "移除 " + name, false, () -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("移除 " + name + "？").setMessage("只移除导入副本，保留原始文件。")
                        .setNegativeButton("取消", null).setPositiveButton("移除", (dialog, which) -> {
                            items.remove(index);
                            dictionaries.save(config.edit().putString("items", items.toString()));
                            dictionaries.file(id).delete();
                        }).show());
            }
            org.json.JSONObject system = new org.json.JSONObject(config.getString("system", "{}"));
            org.json.JSONObject original = new org.json.JSONObject(config.getString("original", "{}"));
            java.util.Iterator<String> ids = system.keys();
            if (system.length() == 0 && items.length() == 0) addText(rows, "暂无词库，打开三星键盘后刷新或导入词库。", BODY);
            if (system.length() > 0 && items.length() > 0) addText(rows, "键盘已有词库", BODY);
            while (ids.hasNext()) {
                String id = ids.next();
                String name = system.getString(id);
                boolean empty = config.getString("empty", "").contains(";" + id + ";");
                if (empty || config.getString("missing", "").contains(";" + id + ";")) {
                    property(rows, name.equals(id) ? "本地词库 · " + id : name + " · " + id, empty ? "空词库" : "缺少文件");
                    continue;
                }
                Runnable inspect = () -> PreviewRequest.start(this, id, text -> showWords(name, text));
                if (!original.has(id)) {
                    boolean included = config.getStringSet("included", java.util.Collections.emptySet()).contains(id);
                    dictionaryRow("本地词库 · " + id, included, inspect).setOnCheckedChangeListener((v, checked) -> {
                        java.util.Set<String> idsOn = new java.util.TreeSet<>(
                                config.getStringSet("included", java.util.Collections.emptySet()));
                        if (checked) idsOn.add(id);
                        else idsOn.remove(id);
                        dictionaries.save(config.edit().putStringSet("included", idsOn));
                    });
                    continue;
                }
                boolean on = !config.getStringSet("excluded", java.util.Collections.emptySet()).contains(id);
                dictionaryRow(name + " · " + id, on, inspect).setOnCheckedChangeListener((v, checked) -> {
                    java.util.Set<String> excluded = new java.util.TreeSet<>(
                            config.getStringSet("excluded", java.util.Collections.emptySet()));
                    if (checked) excluded.remove(id);
                    else excluded.add(id);
                    dictionaries.save(config.edit().putStringSet("excluded", excluded));
                });
            }
        } catch (org.json.JSONException e) { addText(rows, "词库列表无法读取", BODY); }
    }

    @Override protected void onDestroy() {
        if (pickerSheet != null) pickerSheet.dismiss();
        if (pendingCollapse != null) screen.removeCallbacks(pendingCollapse);
        if (config != null) config.unregisterOnSharedPreferenceChangeListener(listener);
        super.onDestroy();
    }
}
