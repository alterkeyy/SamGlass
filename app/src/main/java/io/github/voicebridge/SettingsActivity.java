package io.github.voicebridge;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends Activity {
    private SharedPreferences preferences;
    private boolean preferencesShared;
    private Spinner targets;
    private EditText selector;
    private CheckBox diagnostics;
    private TextView status;
    private final List<String> targetIds = new ArrayList<>();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            preferences = getSharedPreferences("bridge", MODE_WORLD_READABLE);
            preferencesShared = true;
        } catch (SecurityException unavailable) {
            preferences = getSharedPreferences("bridge", MODE_PRIVATE);
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(padding, padding, padding, padding);
        scroll.addView(form);
        setContentView(scroll);

        TextView title = label(form, "三星语音切换");
        title.setTextSize(24);
        label(form, "在系统设置中启用目标输入法后，返回这里选择。");
        addButton(form, "打开系统输入法设置",
                () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        targets = new Spinner(this);
        form.addView(targets);

        label(form, "三星语音按钮的完整资源 ID 或无障碍描述");
        selector = new EditText(this);
        selector.setSingleLine(true);
        selector.setHint("留空可先使用诊断模式");
        selector.setText(preferences.getString("selector", ""));
        form.addView(selector);

        diagnostics = new CheckBox(this);
        diagnostics.setText("记录三星按钮资源 ID 到 LSPosed 日志");
        diagnostics.setChecked(preferences.getBoolean("diagnostics", false));
        form.addView(diagnostics);

        status = label(form, preferencesShared ? "" :
                "模块配置目录无法共享。请在 LSPosed 启用模块后重开此应用。");
        addButton(form, "保存", this::save);
        addButton(form, "打开系统输入法选择器",
                () -> getSystemService(InputMethodManager.class).showInputMethodPicker());

        label(form, "试写区");
        EditText sample = new EditText(this);
        sample.setHint("点这里打开键盘，测试语音上屏");
        form.addView(sample);
    }

    @Override
    protected void onResume() {
        super.onResume();
        int previous = targets.getSelectedItemPosition();
        String selected = previous >= 0 && previous < targetIds.size()
                ? targetIds.get(previous) : preferences.getString("target", "");
        targetIds.clear();
        targetIds.add("");
        List<String> labels = new ArrayList<>();
        labels.add("请选择目标输入法");
        for (InputMethodInfo info : getSystemService(InputMethodManager.class)
                .getEnabledInputMethodList()) {
            if (!"com.samsung.android.honeyboard".equals(info.getPackageName())) {
                targetIds.add(info.getId());
                labels.add(info.loadLabel(getPackageManager()) + " · " + info.getId());
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        targets.setAdapter(adapter);
        targets.setSelection(Math.max(0, targetIds.indexOf(selected)));
    }

    private void save() {
        int selection = targets.getSelectedItemPosition();
        String target = selection >= 0 && selection < targetIds.size()
                ? targetIds.get(selection) : "";
        boolean saved = preferences.edit().putString("target", target)
                .putString("selector", selector.getText().toString().trim())
                .putBoolean("diagnostics", diagnostics.isChecked()).commit();
        if (!saved) {
            status.setText("保存失败，请重试。");
        } else if (!preferencesShared) {
            status.setText("已保存到应用。启用 LSPosed 模块后重开应用并再次保存。");
        } else {
            status.setText("已保存。留空任一项时，三星语音入口保持原有行为。");
        }
    }

    private static TextView label(LinearLayout form, String content) {
        TextView view = new TextView(form.getContext());
        view.setText(content);
        form.addView(view);
        return view;
    }

    private void addButton(LinearLayout form, String title, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setOnClickListener(view -> action.run());
        form.addView(button);
    }
}
