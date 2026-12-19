package io.github.batterSamKeyboard;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.ViewCompat;

import dev.oneuiproject.oneui.layout.ToolbarLayout;
import dev.oneuiproject.oneui.widget.BottomTabLayout;
import dev.oneuiproject.oneui.widget.RoundedLinearLayout;
import dev.oneuiproject.oneui.widget.SemToast;
import dev.oneuiproject.oneui.widget.Separator;
import dev.oneuiproject.oneui.widget.SwitchItemView;

import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends AppCompatActivity {
    private static final String PICKER_LABEL = "每次询问";

    private SharedPreferences preferences;

    private ToolbarLayout screen;
    private LinearLayout content;
    private PreferenceRow targetRow, speechRow, speechOptions;
    private SpeechSettings speechSettings;
    private KeyboardPicker pickerSheet;
    private TextView status;
    private EditText selector;
    private SwitchItemView enabled;
    private LinearLayout advanced;
    private View returnCard;
    private LinearLayout returnOptions;
    private SwitchItemView autoReturn, everyHide;
    private TextView returnHint;
    private SwitchItemView diagnostics;
    private EditText sample;
    private boolean previewActive;
    private String selectedTarget;
    private final List<InputMethodInfo> targets = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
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
        targetRow.item.setShowTopDivider(true);
        targetRow.setMinimumHeight(dp(68));
        routing.addView(targetRow);

        createReturnSettings();
        LinearLayout verify = addCard("听写试用");
        sample = OneUi.editor(verify, "试写区", true);
        sample.setId(View.generateViewId());
        sample.setImeOptions(sample.getImeOptions() | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        sample.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sample.setMinLines(2);
        sample.setSaveEnabled(false);
        addText(verify, "长按带麦克风图标的空格键，试用语音输入。", BODY);
        addButton(verify, "选择键盘或切回三星", false,
                () -> getSystemService(InputMethodManager.class).showInputMethodPicker());

        LinearLayout trigger = addCard("高级设置");
        PreferenceRow more = new PreferenceRow(this, "手动匹配语音按钮", R.drawable.ic_settings, R.drawable.ic_down);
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
        selector = OneUi.editor(trigger, "三星语音按钮（选填）", true);
        selector.setSingleLine();
        selector.setText(state == null ? preferences.getString(BridgeConfig.SELECTOR, "")
                : state.getString("selector", ""));
        addText(trigger, "留空自动识别。填写完整资源 ID 或无障碍描述可指定语音按钮。", BODY);
        diagnostics = addSwitch(trigger, "记录按钮资源 ID", preferences.getBoolean(BridgeConfig.DIAGNOSTICS, false));
        addText(trigger, "在 logcat 日志中查找 SamGlass；仅记录按钮资源名。",
                androidx.appcompat.R.style.TextAppearance_AppCompat_Body1);

        addButton(advanced, "保存高级设置", false, this::save);

        if (state != null) {
            enabled.setChecked(state.getBoolean("enabled"));
            diagnostics.setChecked(state.getBoolean("diagnostics"));
        }
        OneUi.onChange(enabled, checked -> saveRouting(false));
        selectPage(state == null ? 0 : state.getInt("page", 0));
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
            getSystemService(InputMethodManager.class).restartInput(sample);
        }
        targets.clear();
        for (InputMethodInfo info : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) {
            if (!BridgeConfig.SAMSUNG.equals(info.getPackageName())) {
                targets.add(info);
            }
        }
        if (selectedTarget.isEmpty()) selectedTarget = BridgeConfig.PICKER;
        displayTarget();
        refreshStatus();
    }

    @Override
    protected void onPause() {
        PreviewRequest.cancel();
        if (wordDialog != null) wordDialog.dismiss();
        previewActive = false;
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", page);
        for (int i = 0; i < scrolls.length; i++) state.putInt("scroll" + i, scrolls[i].getScrollY());
        state.putBoolean("more", advanced.getVisibility() == View.VISIBLE);
        state.putString("target", selectedTarget);
        state.putString("selector", selector.getText().toString());
        state.putBoolean("enabled", enabled.isChecked());
        state.putBoolean("diagnostics", diagnostics.isChecked());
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
            targetRow.summary("键盘不可用，请重选");
        }
    }

    private void createReturnSettings() {
        LinearLayout backSettings = addCard("键盘回切");
        returnCard = (View) backSettings.getParent();
        autoReturn = addSwitch(backSettings, "系统框架自动切回三星", preferences.getBoolean(ReturnSession.ENABLED, false));
        returnHint = addText(backSettings, "", BODY);
        returnOptions = new LinearLayout(this);
        returnOptions.setOrientation(LinearLayout.VERTICAL);
        backSettings.addView(returnOptions);
        everyHide = addSwitch(returnOptions, "每次收起目标输入法都切回三星",
                ReturnSession.everyHide(preferences));
        OneUi.onChange(everyHide, checked -> {
            preferences.edit().putBoolean(ReturnSession.EVERY_HIDE, checked).apply();
            displayStatus();
        });
        LinearLayout delayOptions = new LinearLayout(this);
        delayOptions.setOrientation(LinearLayout.VERTICAL);
        returnOptions.addView(delayOptions);
        int delay = ReturnSession.delay(preferences.getInt(ReturnSession.DELAY, ReturnSession.DEFAULT_DELAY));
        TextView caption = addText(delayOptions, delayLabel(delay), BODY);
        OneUi.seek(delayOptions, "自动切回延迟", ReturnSession.MAX_DELAY, delay, 50, value -> {
            caption.setText(delayLabel(value));
            preferences.edit().putInt(ReturnSession.DELAY, value).apply();
        });
        OneUi.onChange(autoReturn, checked -> {
            preferences.edit().putBoolean(ReturnSession.ENABLED, checked).apply();
            displayStatus();
        });
    }

    private static String delayLabel(int ms) {
        return ms == 0 ? "切回时间  ·  立即" : "切回延迟  ·  " + ms + " 毫秒";
    }

    private void saveRouting(boolean targetChanged) {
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
        InputMethodInfo target = findTarget(selectedTarget);
        returnCard.setVisibility(direct ? View.GONE : View.VISIBLE);
        autoReturn.setEnabled(fixedTarget);
        returnOptions.setVisibility(fixedTarget && autoReturn.isChecked() ? View.VISIBLE : View.GONE);
        String scope = App.grantedScope.contains(ReturnSession.SYSTEM)
                ? "系统框架已授权，首次授权后请重启手机。"
                : "请勾选 LSPosed 系统框架并重启手机。";
        if (fixedTarget && target == null) {
            returnHint.setText("目标键盘不可用，请先重新选择输入法。");
        } else if (!fixedTarget) {
            returnHint.setText("请选择固定目标输入法后再开启。");
        } else if (!autoReturn.isChecked()) {
            returnHint.setText("开启后，收起目标键盘时自动切回三星。" + scope);
        } else if (!enabled.isChecked()) {
            returnHint.setText("开启「替换三星语音输入」后生效。" + scope);
        } else {
            CharSequence label = target.loadLabel(getPackageManager());
            returnHint.setText(scope + "\n" + (everyHide.isChecked()
                    ? "手动切到「" + label + "」后也会回切。" : "仅在三星键盘发起切换后生效。"));
        }
        if (!enabled.isChecked()) {
            status.setText("开启后，长按空格使用下方选定的语音输入方式。");
        } else if (!App.connected) {
            status.setText(R.string.scope_keyboard);
        } else if (direct) {
            status.setText("长按空格开始听写，点完成后在原输入框插入文字。");
        } else if (!BridgeConfig.PICKER.equals(selectedTarget) && target == null) {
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
        selector.setError(null);
        if (!BridgeConfig.validSelector(match)) {
            selector.setError("请输入完整的资源名称或无障碍描述。");
            return;
        }
        if (preferences.edit().putString(BridgeConfig.TARGET, selectedTarget)
                .putString(BridgeConfig.SELECTOR, match)
                .putBoolean(BridgeConfig.ENABLED, enabled.isChecked())
                .putBoolean(BridgeConfig.DIAGNOSTICS, diagnostics.isChecked()).commit()) {
            refreshStatus();
            notifyUser(App.connected ? "设置已保存。" : "设置已保存。启用 LSPosed 模块后请重开应用并再次保存。");
        } else {
            notifyUser("保存失败，请重试。");
        }
    }

    private EditText homeInput;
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
        if (height > 0) screen.setExpanded(false, false);
        for (LinearLayout body : sections) {
            if (body != null) body.setPadding(0, 0, 0, dp(height > 0 ? 24 : 96));
        }
        dock.setVisibility(height > 0 ? View.GONE : View.VISIBLE);
        dockFade.setVisibility(dock.getVisibility());
        if (dockFade.getLayoutParams().height != bottom + dp(104)) {
            dockFade.getLayoutParams().height = bottom + dp(104);
            dockFade.requestLayout();
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) dock.getLayoutParams();
        int dockBottom = bottom + dp(12);
        if (params.bottomMargin != dockBottom || params.leftMargin != screen.getPaddingLeft() + dp(14)
                || params.rightMargin != screen.getPaddingRight() + dp(14)) {
            params.setMargins(screen.getPaddingLeft() + dp(14), 0, screen.getPaddingRight() + dp(14), dockBottom);
            dock.setLayoutParams(params);
        }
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
        } else if (lastImeHeight > 0
                && preferences.getBoolean(ReturnSession.ENABLED, false)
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
        FrameLayout canvas = new FrameLayout(this);
        canvas.setClipChildren(false);
        screen = (ToolbarLayout) getLayoutInflater().inflate(R.layout.settings, canvas, false);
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
        android.content.res.Configuration layout = getResources().getConfiguration();
        if (layout.screenHeightDp < 700 || layout.fontScale > 1.25f) {
            screen.setExpanded(false, false);
        }
        toolbar = screen.getToolbar();
        FrameLayout pages = screen.findViewById(R.id.settings_pages);
        dockFade = new View(this);
        int fadeColor = getColor(R.color.dock_fade);
        dockFade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{fadeColor & 0x00ffffff, (fadeColor & 0x00ffffff) | 0x55000000, fadeColor}));
        canvas.addView(dockFade, new FrameLayout.LayoutParams(-1, dp(104), Gravity.BOTTOM));
        dock = new FloatingDock(this, screen);
        dock.setId(R.id.floating_dock);
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(-1, dp(64),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        position.setMargins(dp(14), 0, dp(14), dp(12));
        canvas.addView(dock, position);
        navigation = dock.findViewById(R.id.main_navigation);
        screen.getViewTreeObserver().addOnScrollChangedListener(dock::refreshGlass);
        for (int i = 0; i < tabs.length; i++) {
            ImeScrollView scroll = new ImeScrollView(this);
            scroll.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            pages.addView(scroll);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(0, 0, 0, dp(96));
            scroll.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                    (view, x, y, oldX, oldY) -> {
                        if (view == scrolls[page] && lastImeHeight == 0) {
                            dock.onScroll(y, y - oldY, !view.canScrollVertically(1));
                        }
                    });
            body.setFocusableInTouchMode(true);
            scroll.addView(body);
            sections[i] = body;
            scrolls[i] = scroll;
        }
        navigation.setOnMenuItemClickListener(item -> {
            for (int i = 0; i < pageIds.length; i++) {
                if (pageIds[i] == item.getItemId()) {
                    showPage(i);
                    return true;
                }
            }
            return false;
        });
        return canvas;
    }

    private void selectPage(int index) {
        showPage(index);
        navigation.setSelectedItem(pageIds[index]);
    }

    private void showPage(int index) {
        if (index != page) {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(screen.getWindowToken(), 0);
            scrolls[page].clearFocus();
            scrolls[page].setVisibility(View.GONE);
        }
        page = index;
        scrolls[page].setVisibility(View.VISIBLE);
        dock.showPage(index);
        if (refreshButton != null) refreshButton.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
        screen.setTitle(page == 0 ? "SamGlass" : getString(tabs[page]));
        if (page != 0) screen.setExpanded(false, false);
    }

    private final int[] pageIds = {R.id.page_home, R.id.page_glass, R.id.page_dictionary, R.id.page_voice};
    private final int[] tabs = {R.string.tab_home, R.string.tab_glass, R.string.tab_dictionary, R.string.tab_voice};
    private final ImeScrollView[] scrolls = new ImeScrollView[4];
    private final LinearLayout[] sections = new LinearLayout[4];
    private View dockFade;
    private FloatingDock dock;
    private BottomTabLayout navigation;
    private Toolbar toolbar;
    private ImageButton refreshButton;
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
        LinearLayout panel = addCard("星璃  ·  " + version(getPackageName()));
        PreferenceRow state = new PreferenceRow(this, "", 0, 0);
        state.appIcon(getApplicationInfo().loadIcon(getPackageManager()));
        state.item.setIconSize(dp(52));
        state.item.setClickable(false);
        state.item.setFocusable(false);
        connection = state.title;
        connection.setTextSize(21);
        connection.setTypeface(Typeface.DEFAULT_BOLD);
        framework = state.item.getSummaryView();
        framework.setVisibility(View.VISIBLE);
        panel.addView(state);
        ImageButton refresh = new ImageButton(this, null, androidx.appcompat.R.attr.actionButtonStyle);
        refresh.setImageDrawable(OneUi.icon(this, R.drawable.ic_refresh, getColor(R.color.settings_text)));
        refresh.setId(R.id.refresh_connection);
        refresh.setContentDescription(getString(R.string.refresh_connection));
        refresh.setOnClickListener(v -> probe());
        toolbar.addView(refresh, new androidx.appcompat.widget.Toolbar.LayoutParams(dp(48), dp(48),
                Gravity.END | Gravity.CENTER_VERTICAL));
        refreshButton = refresh;
        LinearLayout inline = new LinearLayout(this);
        inline.setOrientation(LinearLayout.VERTICAL);
        panel.addView(inline);
        homeInput = previewField(inline, "首页试写");
        homeInput.setId(R.id.home_preview);
        inline.setVisibility(View.GONE);
        Button preview = addButton(panel, "打开键盘预览", true, () -> {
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
        LinearLayout overview = addCard("功能状态");
        int[] icons = {R.drawable.nav_glass, R.drawable.nav_book, R.drawable.nav_mic};
        String[] names = {"键盘美化", "词库调整", "语音输入"};
        for (int i = 0; i < shortcuts.length; i++) {
            int tab = i + 1;
            PreferenceRow row = new PreferenceRow(this, names[i], icons[i], R.drawable.ic_arrow);
            row.setOnClickListener(v -> selectPage(tab));
            row.item.setShowTopDivider(i > 0);
            shortcuts[i] = row;
            overview.addView(row);
        }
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
        about.item.setShowTopDivider(true);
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
        addText(info, "应用包名", androidx.appcompat.R.style.TextAppearance_AppCompat_Subhead);
        addText(info, getPackageName(), BODY).setTextIsSelectable(true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(info);
        OneUi.dialog(this)
                .setTitle("设备与应用信息").setView(scroll).setPositiveButton("完成", null).show();
    }

    private TextView property(LinearLayout parent, String name, String value) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(38));
        TextView label = new TextView(this);
        label.setTextAppearance(BODY);
        label.setTextSize(16);
        label.setText(name);
        line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        TextView field = new TextView(this);
        field.setMaxWidth(dp(Math.min(280, getResources().getConfiguration().screenWidthDp / 2)));
        field.setTextAppearance(androidx.appcompat.R.style.TextAppearance_AppCompat_Subhead);
        field.setTextColor(OneUi.accent(this));
        field.setText(value);
        line.addView(field);
        OneUi.inset(parent, line, 2);
        return field;
    }

    private void probe() {
        config.edit().putLong("probe", android.os.SystemClock.elapsedRealtimeNanos()).apply();
        ModuleConfig.changed(this);
    }

    private LinearLayout addCard(String heading) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        content.addView(group, -1, -2);
        Separator title = new Separator(this);
        title.setText(heading);
        title.setAllCaps(false);
        title.setAccessibilityHeading(true);
        group.addView(title, -1, -2);
        RoundedLinearLayout body = (RoundedLinearLayout) getLayoutInflater()
                .inflate(R.layout.one_section, group, false);
        body.setPadding(0, dp(4), 0, dp(8));
        group.addView(body);
        return body;
    }

    private TextView addText(LinearLayout parent, String text, int appearance) {
        TextView view = new TextView(this);
        view.setTextAppearance(appearance);
        view.setTextColor(getColor(R.color.settings_detail));
        view.setTextSize(14);
        view.setLineSpacing(dp(2), 1f);
        view.setText(text);
        OneUi.inset(parent, view, 6);
        return view;
    }

    private SwitchItemView addSwitch(LinearLayout parent, String label, boolean checked) {
        return OneUi.toggle(parent, label, checked);
    }

    private Button addButton(LinearLayout parent, String title, boolean primary, Runnable action) {
        return OneUi.action(parent, title, primary, action);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void notifyUser(String message) {
        SemToast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show();
    }
    private static final int BODY = androidx.appcompat.R.style.TextAppearance_AppCompat_Body1;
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
        SwitchItemView stroke = addSwitch(glass, "按键玻璃描边", config.getBoolean("stroke", true));
        LinearLayout lighting = new LinearLayout(this);
        lighting.setOrientation(LinearLayout.VERTICAL);
        glass.addView(lighting);
        int strength = ModuleConfig.appearance(config).getInt("edgeStrength");
        slider(lighting, "描边强度", "edgeStrength", 100, strength, "%");
        lighting.setVisibility(stroke.isChecked() ? View.VISIBLE : View.GONE);
        OneUi.onChange(stroke, checked -> {
            lighting.setVisibility(checked ? View.VISIBLE : View.GONE);
            config.edit().putBoolean("stroke", checked).apply();
            ModuleConfig.changed(this);
        });
        sliders(glass, 2, 3);
        LinearLayout backdrop = addCard("背景");
        SwitchItemView joined = addSwitch(backdrop, "统一三段背景", config.getBoolean("joined", true));
        addText(backdrop, "顶部和底部跟随键盘。相邻圆角设为 0 可无缝连接。", BODY);
        sliders(backdrop, 0, 2);
        new CornerPanel(addCard("圆角"), config);
        LinearLayout top = barCard("顶部工具栏与候选栏", "top", 4);
        LinearLayout bottom = barCard("底部导航栏", "bottom", 7);
        top.setVisibility(joined.isChecked() ? View.GONE : View.VISIBLE);
        bottom.setVisibility(top.getVisibility());
        OneUi.onChange(joined, checked -> {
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
        systemDict.item.setShowTopDivider(true);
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
        caption.setTextColor(OneUi.accent(this));
        caption.setPadding(dp(10), dp(3), dp(10), dp(3));
        caption.setMinWidth(dp(60));
        caption.setGravity(Gravity.CENTER);
        caption.setFontFeatureSettings("tnum");
        OneUi.seek(glass, title, limit, value, 1, v -> {
            caption.setText(v + unit);
            config.edit().putInt(key, Math.round(v * (float) max / limit)).apply();
            ModuleConfig.changed(this);
        });
    }

    private EditText previewField(LinearLayout parent, String title) {
        EditText editor = OneUi.editor(parent, title, true);
        editor.setSaveEnabled(false);
        editor.setSingleLine();
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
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
        OneUi.onChange(addSwitch(parent, title, config.getBoolean(key, def)), checked -> {
            SharedPreferences.Editor editor = config.edit().putBoolean(key, checked);
            if (key.equals("dictionary")) dictionaries.save(editor);
            else {
                editor.apply();
                ModuleConfig.changed(this);
            }
        });
    }

    private AlertDialog wordDialog;

    private void showWords(String title, String text) {
        if (isFinishing() || isDestroyed() || !previewActive || page != 2) return;
        wordDialog = OneUi.dialog(this)
                .setTitle(title).setMessage(text).setPositiveButton("关闭", null).create();
        if (wordDialog.getWindow() != null) wordDialog.getWindow().addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE);
        wordDialog.show();
    }

    private SwitchItemView dictionaryRow(String title, boolean on, Runnable inspect) {
        SwitchItemView toggle = OneUi.toggle(rows, title, on);
        toggle.setSeparateSwitch(true);
        toggle.setSummary("查看词条");
        toggle.setOnClickListener(v -> inspect.run());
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
                SwitchItemView sw = addSwitch(rows, name, item.getBoolean("enabled"));
                OneUi.onChange(sw, checked -> {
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
                Button remove = addButton(rows, "移除 " + name, false, () -> OneUi.dialog(this)
                        .setTitle("移除 " + name + "？").setMessage("只移除导入副本，保留原始文件。")
                        .setNegativeButton("取消", null).setPositiveButton("移除", (dialog, which) -> {
                            items.remove(index);
                            dictionaries.save(config.edit().putString("items", items.toString()));
                            dictionaries.file(id).delete();
                        }).show());
                remove.setTextColor(getColor(R.color.settings_danger));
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
                    OneUi.onChange(dictionaryRow("本地词库 · " + id, included, inspect), checked -> {
                        java.util.Set<String> idsOn = new java.util.TreeSet<>(
                                config.getStringSet("included", java.util.Collections.emptySet()));
                        if (checked) idsOn.add(id);
                        else idsOn.remove(id);
                        dictionaries.save(config.edit().putStringSet("included", idsOn));
                    });
                    continue;
                }
                boolean on = !config.getStringSet("excluded", java.util.Collections.emptySet()).contains(id);
                OneUi.onChange(dictionaryRow(name + " · " + id, on, inspect), checked -> {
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
