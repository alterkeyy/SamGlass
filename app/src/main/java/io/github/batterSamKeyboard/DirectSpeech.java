package io.github.batterSamKeyboard;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.ResultReceiver;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.DataOutputStream;
import java.util.List;
import java.util.UUID;

/** Runs only after an explicit Samsung voice action. No surrounding text is requested. */
final class DirectSpeech implements RecognitionListener {
    private final InputMethodService ime;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Bundle config;
    private final String mode;
    private final String token = UUID.randomUUID().toString();
    private final EditorInfo editor;
    private final InputConnection connection;
    private ViewGroup host;
    private LinearLayout panel;
    private TextView status;
    private Button done;
    private SpeechRecognizer recognizer;
    private volatile boolean ended;
    private volatile boolean stopping;
    private volatile AudioRecord recording;
    private String pendingText;
    private final Runnable timeout = () -> fail("识别超时");

    DirectSpeech(InputMethodService ime, SharedPreferences prefs) {
        this.ime = ime;
        editor = ime.getCurrentInputEditorInfo();
        connection = ime.getCurrentInputConnection();
        config = SpeechConfig.publicSettings(prefs);
        mode = config.getString(SpeechConfig.MODE);
    }

    static boolean allowed(int input) {
        int category = input & InputType.TYPE_MASK_CLASS;
        int variation = input & InputType.TYPE_MASK_VARIATION;
        return category == InputType.TYPE_CLASS_TEXT && variation != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    void start() {
        if (editor == null || !allowed(editor.inputType) || connection == null) {
            fail("请在普通文本框中使用听写");
            return;
        }
        if (ime.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            fail("请先为三星键盘开启麦克风权限");
            return;
        }
        try {
            show();
            panel.postOnAnimation(this::beginListening);
        } catch (RuntimeException | LinkageError error) {
            fail("无法启动语音识别，请检查服务和权限");
        }
    }

    private void beginListening() {
        if (ended || stopping) return;
        if (!panel.isShown() || !ime.isInputViewShown() || ime.getCurrentInputEditorInfo() != editor) {
            cancel();
            return;
        }
        try {
            if (SpeechConfig.SYSTEM.equals(mode)) startSystem();
            else if (SpeechConfig.cloud(mode)) startCloud();
            else fail("未选择识别服务");
            if (!ended) main.postDelayed(this::stop, config.getInt("duration") * 1000L);
        } catch (RuntimeException | LinkageError error) {
            fail("无法启动语音识别，请检查服务和权限");
        }
    }

    private int dp(int n) { return Math.round(n * ime.getResources().getDisplayMetrics().density); }

    private void show() {
        host = (ViewGroup) ime.getWindow().getWindow().getDecorView();
        panel = new LinearLayout(ime);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        panel.setClickable(true);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(28));
        background.setColor(dark() ? 0xff252527 : Color.WHITE);
        panel.setBackground(background);
        panel.setElevation(dp(8));
        Button cancel = button("取消", false);
        cancel.setOnClickListener(v -> cancel());
        status = new TextView(ime);
        status.setGravity(Gravity.CENTER);
        status.setTextColor(dark() ? 0xfff5f5f5 : 0xff171717);
        status.setTextSize(15);
        status.setMaxLines(4);
        status.setText(SpeechConfig.label(mode) + "\n正在听…");
        panel.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        done = button("完成", true);
        done.setOnClickListener(v -> {
            if (pendingText != null) commit(pendingText);
            else stop();
        });
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        params.setMargins(dp(12), 0, dp(12), dp(58));
        host.addView(panel, params);
    }

    // This panel lives in the IME process. Only use host resources here.
    private boolean dark() {
        return (ime.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private Button button(String label, boolean primary) {
        Button b = new Button(ime, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        int accent = dark() ? 0xff9bbfff : 0xff215dc5;
        b.setTextColor(primary ? (dark() ? 0xff122848 : Color.WHITE) : accent);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(primary ? accent : Color.TRANSPARENT);
        fill.setCornerRadius(dp(28));
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x24000000), fill, null));
        b.setTextSize(16);
        b.setMinHeight(dp(48));
        b.setPadding(dp(4), dp(4), dp(4), dp(4));
        panel.addView(b, dp(76), -2);
        return b;
    }

    private void startSystem() {
        String service = config.getString("service", "");
        if (SpeechConfig.DEVICE.equals(service) && android.os.Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(ime)) {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(ime);
        } else {
            ComponentName component = ComponentName.unflattenFromString(service);
            if (component == null || !SpeechConfig.allowedService(component.getPackageName())) {
                fail("请先选择可用的手机语音服务");
                return;
            }
            recognizer = SpeechRecognizer.createSpeechRecognizer(ime, component);
        }
        recognizer.setRecognitionListener(this);
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        String language = config.getString("language", "");
        if (!language.isEmpty()) intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        recognizer.startListening(intent);
    }

    private void startCloud() {
        Bundle request = new Bundle();
        request.putString("mode", mode);
        request.putParcelable("receiver", new ResultReceiver(main) {
            @Override protected void onReceiveResult(int code, Bundle result) {
                if (ended) return;
                String text = result.getString("text", "");
                if (code == SpeechConfig.PARTIAL) status.setText(text);
                else if (code == SpeechConfig.FINAL) finish(text);
                else fail(text);
            }
        });
        Bundle reply = ime.getContentResolver().call(DictationProvider.URI, SpeechConfig.START, token, request);
        ParcelFileDescriptor pipe = reply == null ? null : reply.getParcelable("pipe");
        if (pipe == null) { fail("识别配置不可用，请重新保存"); return; }
        new Thread(() -> record(pipe), "SamGlass-Voice").start();
    }

    @android.annotation.SuppressLint("MissingPermission")
    private void record(ParcelFileDescriptor pipe) {
        AudioRecord mic = null;
        try (DataOutputStream out = new DataOutputStream(new ParcelFileDescriptor.AutoCloseOutputStream(pipe))) {
            if (ended || stopping) { out.writeShort(0); return; }
            int size = AudioRecord.getMinBufferSize(SpeechConfig.RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SpeechConfig.RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(size * 2, 16000));
            recording = mic;
            if (stopping || ended) { out.writeShort(0); return; }
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException();
            byte[] part = new byte[3200];
            int left = config.getInt("duration") * SpeechConfig.RATE * 2;
            while (!ended && !stopping && left > 0) {
                int n = mic.read(part, 0, Math.min(left, part.length));
                if (n <= 0 && (stopping || ended)) break;
                if (n <= 0) throw new IllegalStateException();
                if (ended) break;
                out.writeShort(n);
                out.write(part, 0, n);
                left -= n;
            }
            if (mic.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) mic.stop();
            out.writeShort(ended ? -1 : 0);
            if (!ended) main.post(this::stop);
        } catch (Exception failure) {
            main.post(() -> fail("录音中断，请检查麦克风和网络"));
        } finally {
            recording = null;
            if (mic != null) mic.release();
        }
    }

    private void stopMic() {
        AudioRecord mic = recording;
        if (mic != null) {
            try { mic.stop(); } catch (IllegalStateException ignored) {}
        }
    }

    private void stop() {
        if (ended || stopping) return;
        stopping = true;
        stopMic();
        done.setEnabled(false);
        status.setText("正在识别…");
        main.postDelayed(timeout, 65000);
        if (recognizer != null) {
            try { recognizer.stopListening(); }
            catch (RuntimeException e) { fail("手机语音服务已断开"); }
        }
    }

    private void finish(String text) {
        if (ended || pendingText != null) return;
        main.removeCallbacksAndMessages(null);
        stopping = true;
        if (text == null || text.trim().isEmpty()) { fail("没有识别到语音"); return; }
        if (!config.getBoolean("confirm")) { commit(text); return; }
        pendingText = text;
        status.setText(text);
        done.setText("插入");
        done.setEnabled(true);
    }

    private void commit(String text) {
        if (ended) return;
        try {
            if (!ime.isInputViewShown() || ime.getCurrentInputEditorInfo() != editor
                    || ime.getCurrentInputConnection() != connection || !connection.commitText(text, 1)) {
                fail("输入框已改变，未插入文字");
            }
        } catch (RuntimeException e) { fail("原输入框已关闭"); } finally { cancel(); }
    }

    boolean active() { return !ended; }

    void cancel() {
        if (ended) return;
        ended = true;
        stopMic();
        main.removeCallbacksAndMessages(null);
        if (recognizer != null) {
            try { recognizer.cancel(); recognizer.destroy(); } catch (RuntimeException ignored) {}
        } else if (SpeechConfig.cloud(mode)) {
            try { ime.getContentResolver().call(DictationProvider.URI, SpeechConfig.CANCEL, token, null); }
            catch (RuntimeException ignored) {}
        }
        if (host != null && panel != null) host.removeView(panel);
        pendingText = null;
    }

    private void fail(String message) {
        if (ended) return;
        cancel();
        Toast.makeText(ime, message, Toast.LENGTH_SHORT).show();
    }

    private String first(Bundle results) {
        List<String> texts = results == null ? null : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return texts == null || texts.isEmpty() ? "" : texts.get(0);
    }

    @Override public void onResults(Bundle results) { finish(first(results)); }
    @Override public void onPartialResults(Bundle results) {
        String text = first(results);
        if (!ended && pendingText == null && !text.isEmpty()) status.setText(text);
    }
    @Override public void onError(int error) { fail("手机识别服务错误 · " + error); }
    @Override public void onEndOfSpeech() { if (!ended) status.setText("正在识别…"); }
    @Override public void onReadyForSpeech(Bundle params) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rms) {}
    @Override public void onBufferReceived(byte[] buffer) {}
    @Override public void onEvent(int eventType, Bundle params) {}
}
