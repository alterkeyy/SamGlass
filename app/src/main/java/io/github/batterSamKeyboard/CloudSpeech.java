package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.ResultReceiver;


import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** App-side network boundary. The keyboard gets only a write pipe and result callback. */
final class CloudSpeech implements Runnable {
    private static final OkHttpClient HTTP = new OkHttpClient.Builder().followRedirects(false)
            .followSslRedirects(false).retryOnConnectionFailure(false).connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS).callTimeout(60, TimeUnit.SECONDS).build();
    private static volatile CloudSpeech active;
    private final android.app.Application context;
    private final ResultReceiver receiver;
    private final String mode, token, language, model, url, secretId;
    private final ParcelFileDescriptor input;
    private final AtomicBoolean ended = new AtomicBoolean();
    private final android.os.Handler timer = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable expire = () -> {
        send(SpeechConfig.ERROR, "识别超时");
        cancel();
    };
    private volatile Call call;
    private volatile QwenStream realtime;

    static synchronized Bundle handle(Context c, String method, String token, Bundle extras) {
        Bundle out = new Bundle();
        if (SpeechConfig.CANCEL.equals(method)) {
            if (active != null && active.token.equals(token)) active.cancel();
            return out;
        }
        SharedPreferences p = SpeechConfig.local(c);
        String mode = p.getString(SpeechConfig.MODE, "");
        if (token == null || extras == null || !SpeechConfig.cloud(mode) || !mode.equals(extras.getString("mode"))
                || !c.getSharedPreferences(BridgeConfig.FILE, 0).getBoolean(BridgeConfig.ENABLED, false)) return out;
        ResultReceiver receiver = extras.getParcelable("receiver");
        if (receiver == null) return out;
        try {
            if (active != null) active.cancel();
            ParcelFileDescriptor[] pair = ParcelFileDescriptor.createReliablePipe();
            CloudSpeech job = new CloudSpeech(c, p, mode, token, receiver, pair[0]);
            active = job;
            out.putParcelable("pipe", pair[1]);
            new Thread(job, "SamGlass-Transcribe").start();
        } catch (IOException | IllegalArgumentException e) {
            out.putString("error", "无法建立识别会话");
        }
        return out;
    }

    private CloudSpeech(Context c, SharedPreferences p, String mode, String token,
                        ResultReceiver receiver, ParcelFileDescriptor input) {
        context = (android.app.Application) c.getApplicationContext();
        this.mode = mode;
        this.token = token;
        this.receiver = receiver;
        this.input = input;
        language = p.getString(mode + ".language", "");
        model = p.getString("openai.model", "whisper-1");
        boolean international = p.getBoolean("international", false);
        url = SpeechConfig.url(mode, international, p.getString("openai.url", SpeechConfig.DEFAULT_URL));
        secretId = SpeechConfig.secretId(mode, international, url);
    }

    private void send(int code, String text) {
        if (code != SpeechConfig.PARTIAL && !ended.compareAndSet(false, true)) return;
        if (code == SpeechConfig.PARTIAL && ended.get()) return;
        Bundle result = new Bundle();
        result.putString("text", text);
        receiver.send(code, result);
    }

    private void cancel() {
        ended.set(true);
        if (realtime != null) realtime.close();
        if (call != null) call.cancel();
        try { input.close(); } catch (IOException ignored) {}
    }

    @Override public void run() {
        timer.postDelayed(expire, 125000);
        try (java.io.DataInputStream stream = new java.io.DataInputStream(new ParcelFileDescriptor.AutoCloseInputStream(input))) {
            String key = SpeechSecrets.read(context, secretId);
            if (key.isEmpty() && !SpeechConfig.OPENAI.equals(mode)) {
                send(SpeechConfig.ERROR, "请在 SamGlass 中配置 API Key");
                return;
            }
            boolean live = SpeechConfig.REALTIME.equals(mode);
            if (live) {
                realtime = new QwenStream(language, text -> send(SpeechConfig.PARTIAL, text));
                if (ended.get()) return;
                realtime.connect(HTTP, SpeechApi.request(mode, url, key, language, model, null));
            }
            ByteArrayOutputStream audio = new ByteArrayOutputStream();
            byte[] buf = new byte[3200];
            int n, total = 0;
            while (!ended.get() && (n = stream.readUnsignedShort()) != 0) {
                if (n > buf.length || (n & 1) != 0) throw new IOException();
                stream.readFully(buf, 0, n);
                total += n;
                if (total > SpeechConfig.RATE * 2 * 60) throw new IOException();
                if (live) {
                    realtime.append(buf, n);
                } else audio.write(buf, 0, n);
            }
            if (ended.get()) return;
            if (total < 3200) {
                send(SpeechConfig.ERROR, "录音太短，请重试");
                return;
            }
            if (live) {
                send(SpeechConfig.FINAL, realtime.finish());
            } else {
                Request request = SpeechApi.request(mode, url, key, language, model, audio.toByteArray());
                call = HTTP.newCall(request);
                if (ended.get()) return;
                try (Response response = call.execute()) {
                    if (!response.isSuccessful()) {
                        send(SpeechConfig.ERROR, "识别失败 · HTTP " + response.code());
                        return;
                    }
                    String status = response.header("X-Api-Status-Code");
                    if (SpeechConfig.DOUBAO.equals(mode) && status != null && !"20000000".equals(status)) {
                        send(SpeechConfig.ERROR, "豆包识别失败 · " + status);
                        return;
                    }
                    String body = response.peekBody(512 * 1024).string();
                    send(SpeechConfig.FINAL, SpeechApi.text(mode, body));
                }
            }
        } catch (Exception e) {
            send(SpeechConfig.ERROR, e instanceof IOException ? "网络或录音中断，请重试" : "无法识别，请检查服务配置");
        } finally {
            timer.removeCallbacks(expire);
            if (realtime != null) realtime.close();
            synchronized (CloudSpeech.class) {
                if (active == this) active = null;
            }
        }
    }

}
