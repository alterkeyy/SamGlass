package io.github.batterSamKeyboard;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

final class SpeechSettings {
    private final Activity activity;
    private final SharedPreferences local, bridge;
    private final Runnable refresh, useSamsung;

    SpeechSettings(Activity activity, Runnable refresh, Runnable useSamsung) {
        this.useSamsung = useSamsung;
        this.activity = activity;
        this.refresh = refresh;
        local = SpeechConfig.local(activity);
        bridge = activity.getSharedPreferences(BridgeConfig.FILE, 0);
    }

    String mode() { return bridge.getString(SpeechConfig.MODE, SpeechConfig.IME); }

    void select() {
        int checked = java.util.Arrays.asList(SpeechConfig.IDS).indexOf(mode());
        new MaterialAlertDialogBuilder(activity).setTitle("语音输入方式")
                .setSingleChoiceItems(SpeechConfig.LABELS, checked, (dialog, index) -> {
                    dialog.dismiss();
                    String next = SpeechConfig.IDS[index];
                    if (SpeechConfig.IME.equals(next)) {
                        local.edit().putString(SpeechConfig.MODE, next).apply();
                        bridge.edit().putString(SpeechConfig.MODE, next).apply();
                        refresh.run();
                    } else configure(next);
                }).setNegativeButton("取消", null).show();
    }

    private int dp(int n) { return Math.round(n * activity.getResources().getDisplayMetrics().density); }

    private TextInputEditText field(LinearLayout body, String name, String value, boolean sensitive) {
        TextInputLayout layout = new TextInputLayout(activity, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(name);
        layout.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
        TextInputEditText input = new TextInputEditText(layout.getContext());
        input.setSingleLine();
        input.setSaveEnabled(false);
        input.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        if (sensitive) {
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        }
        input.setText(value);
        layout.addView(input);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        body.addView(layout, params);
        return input;
    }

    private MaterialSwitch toggle(LinearLayout body, String title, boolean initial) {
        MaterialSwitch control = new MaterialSwitch(activity);
        control.setText(title);
        control.setMinHeight(dp(52));
        control.setSwitchPadding(dp(12));
        control.setTextSize(16);
        control.setChecked(initial);
        body.addView(control);
        return control;
    }

    private Spinner options(LinearLayout body, List<String> labels, int selected) {
        Spinner spinner = new Spinner(activity, Spinner.MODE_DIALOG);
        spinner.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, labels));
        spinner.setSelection(Math.max(0, selected));
        body.addView(spinner, -1, dp(56));
        return spinner;
    }

    void configure(String mode) {
        boolean system = SpeechConfig.SYSTEM.equals(mode);
        boolean qwen = SpeechConfig.qwen(mode);
        boolean custom = SpeechConfig.OPENAI.equals(mode);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(8), dp(22), dp(8));
        scroll.addView(body);
        TextView note = new TextView(activity);
        body.addView(note);
        List<String> services = new ArrayList<>(), names = new ArrayList<>();
        if (system) {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(activity)) {
                services.add(SpeechConfig.DEVICE);
                names.add("设备端识别");
            }
            for (ResolveInfo info : activity.getPackageManager().queryIntentServices(
                    new Intent(RecognitionService.SERVICE_INTERFACE), 0)) {
                if (info.serviceInfo == null || !info.serviceInfo.exported
                        || !SpeechConfig.allowedService(info.serviceInfo.packageName)) continue;
                services.add(new android.content.ComponentName(info.serviceInfo.packageName,
                        info.serviceInfo.name).flattenToString());
                names.add(info.loadLabel(activity.getPackageManager()).toString());
            }
            if (services.isEmpty()) {
                new MaterialAlertDialogBuilder(activity).setTitle("没有可用的手机语音服务")
                        .setMessage("未检测到其他可用的语音识别引擎。请先安装或启用系统识别服务，也可以选择云端识别。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("恢复三星原生语音", (d, i) -> useSamsung.run()).show();
                return;
            }
            note.setText("由所选引擎处理声音，是否联网取决于该服务。");
        } else {
            note.setText(SpeechConfig.REALTIME.equals(mode) ? "长按空格后实时发送音频给千问。取消可停止后续发送。"
                    : "长按空格开始录音，点完成后将音频发送给所选服务。可能产生费用。");
        }
        Spinner service = system ? options(body, names, services.indexOf(local.getString("service", ""))) : null;
        Spinner region = qwen ? options(body, java.util.Arrays.asList("地域 · 北京", "地域 · 新加坡"),
                local.getBoolean("international", false) ? 1 : 0) : null;
        TextInputEditText endpoint = custom ? field(body, "转写接口完整地址",
                local.getString("openai.url", SpeechConfig.DEFAULT_URL), false) : null;
        TextInputEditText model = custom ? field(body, "模型", local.getString("openai.model", "whisper-1"), false) : null;
        TextInputEditText key = system ? null : field(body, "API Key", "", true);
        if (!system) {
            TextView info = new TextView(activity);
            info.setText("密钥在本机加密保存。留空沿用该服务和地址已保存的密钥。");
            body.addView(info);
        }
        TextInputEditText language = SpeechConfig.DEEPSEEK.equals(mode) ? null : field(body,
                SpeechConfig.DOUBAO.equals(mode) ? "语言 · 如 zh-CN，留空自动" : "语言 · 如 zh、en，留空自动",
                local.getString(mode + ".language", ""), false);
        TextInputEditText duration = field(body, "最长录音时长 · 5–60 秒",
                Integer.toString(bridge.getInt("duration", 30)), false);
        duration.setInputType(InputType.TYPE_CLASS_NUMBER);
        MaterialSwitch confirm = toggle(body, "识别后确认再插入", bridge.getBoolean("confirm", false));
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity).setTitle(SpeechConfig.label(mode))
                .setView(scroll).setNegativeButton("取消", null).setPositiveButton("保存并使用", null)
                .setNeutralButton(system ? null : "删除密钥", null).create();
        if (dialog.getWindow() != null) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.setOnDismissListener(d -> {
            if (key != null) key.setText("");
        });
        if (!system) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            try {
                String id = secretId(mode, region, endpoint);
                local.edit().remove("key." + id).apply();
                key.setText("");
                toast("已删除当前服务密钥");
            } catch (IllegalArgumentException e) { toast("请检查接口地址"); }
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                int seconds = Integer.parseInt(value(duration));
                if (seconds != SpeechConfig.seconds(seconds)) { duration.setError("请输入 5 到 60"); return; }
                String lang = language == null ? "" : value(language);
                if (!lang.isEmpty() && !lang.matches("[A-Za-z]{2,3}(-[A-Za-z]{2,4})?")) {
                    language.setError("请填写语言代码或留空"); return;
                }
                if (SpeechConfig.MIMO.equals(mode) && !lang.isEmpty() && !lang.equals("zh") && !lang.equals("en")) {
                    language.setError("MiMo 仅支持 zh、en 或留空"); return;
                }
                SharedPreferences.Editor edit = local.edit();
                if (!system) {
                    String id = secretId(mode, region, endpoint);
                    String secret = value(key);
                    if (custom && value(model).isEmpty()) { model.setError("请输入模型名称"); return; }
                    if (secret.isEmpty() && !local.contains("key." + id) && !custom) {
                        key.setError("请填写此服务的 API Key"); return;
                    }
                    if (!secret.isEmpty()) SpeechSecrets.save(activity, id, secret);
                    if (custom) edit.putString("openai.url", value(endpoint)).putString("openai.model", value(model));
                    if (qwen) edit.putBoolean("international", region.getSelectedItemPosition() == 1);
                }
                String component = system ? services.get(service.getSelectedItemPosition()) : "";
                edit.putString("service", component).putString(mode + ".language", lang)
                        .putString(SpeechConfig.MODE, mode).apply();
                bridge.edit().putString(SpeechConfig.MODE, mode).putString("service", component)
                        .putBoolean("confirm", confirm.isChecked()).putInt("duration", seconds)
                        .putString("language", lang).apply();
                dialog.dismiss();
                refresh.run();
                toast("已保存 " + SpeechConfig.label(mode));
            } catch (NumberFormatException e) { duration.setError("请输入录音秒数"); }
            catch (IllegalArgumentException e) { toast("请检查 HTTPS 转写接口地址"); }
            catch (Exception e) { toast("密钥保存失败，请检查系统安全设置"); }
        });
    }

    private static String value(TextInputEditText input) {
        return input.getText().toString().trim();
    }

    private static String secretId(String mode, Spinner region, TextInputEditText endpoint) {
        boolean international = region != null && region.getSelectedItemPosition() == 1;
        String url = SpeechConfig.url(mode, international, endpoint == null ? "" : value(endpoint));
        return SpeechConfig.secretId(mode, international, url);
    }

    private void toast(String text) { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show(); }
}
