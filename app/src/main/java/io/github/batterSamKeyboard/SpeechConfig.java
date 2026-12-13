package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.net.URI;

final class SpeechConfig {
    static final String MODE = "speechMode";
    static final String DEVICE = "@on-device";
    static final String SYSTEM = "system";
    static final String IME = "ime";
    static final String QWEN = "qwen";
    static final String REALTIME = "realtime";
    static final String DOUBAO = "doubao";
    static final String DEEPSEEK = "deepseek";
    static final String MIMO = "mimo";
    static final String OPENAI = "openai";
    static final String[] IDS = {IME, SYSTEM, QWEN, REALTIME, DOUBAO, DEEPSEEK, MIMO, OPENAI};
    static final String[] LABELS = {"切换输入法", "手机语音识别服务", "千问 · 短音频识别", "千问 · 实时识别",
            "豆包 · 极速版", "DeepSeek · 语音识别", "小米 MiMo · 语音识别", "OpenAI 兼容转写"};
    static final String DEFAULT_URL = "https://api.openai.com/v1/audio/transcriptions";
    static final String START = "transcribe";
    static final String CANCEL = "cancelTranscription";
    static final int ERROR = 0, PARTIAL = 1, FINAL = 2;
    static final int RATE = 16000;

    static SharedPreferences local(Context c) {
        return c.getSharedPreferences("speech-private", Context.MODE_PRIVATE);
    }

    static String label(String mode) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(mode)) return LABELS[i];
        return "未识别的服务";
    }

    static boolean allowedService(String pkg) {
        return !"io.github.mangi.eta".equals(pkg);
    }

    static boolean cloud(String mode) {
        for (int i = 2; i < IDS.length; i++) if (IDS[i].equals(mode)) return true;
        return false;
    }

    static boolean qwen(String mode) { return QWEN.equals(mode) || REALTIME.equals(mode); }

    static String url(String mode, boolean international, String custom) {
        String dash = international ? "dashscope-intl.aliyuncs.com" : "dashscope.aliyuncs.com";
        return switch (mode) {
            case QWEN -> "https://" + dash + "/compatible-mode/v1/chat/completions";
            case REALTIME -> "wss://" + dash + "/api-ws/v1/realtime?model=qwen3-asr-flash-realtime";
            case DOUBAO -> "https://openspeech.bytedance.com/api/v3/auc/bigmodel/recognize/flash";
            case DEEPSEEK -> "https://api.deepseek.com/v1/tools/asr";
            case MIMO -> "https://api.xiaomimimo.com/v1/chat/completions";
            case OPENAI -> {
                URI uri = URI.create(custom);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                        || uri.getUserInfo() != null || uri.getFragment() != null || uri.getQuery() != null)
                    throw new IllegalArgumentException("请填写不含密钥和查询参数的 HTTPS 完整地址");
                yield uri.toASCIIString();
            }
            default -> throw new IllegalArgumentException("未知识别服务");
        };
    }

    static String secretId(String mode, boolean international, String url) {
        if (qwen(mode)) return "qwen-" + (international ? "sg" : "cn");
        return OPENAI.equals(mode) ? mode + "-" + url : mode;
    }

    static int seconds(int value) { return Math.max(5, Math.min(60, value)); }

    static Bundle publicSettings(SharedPreferences p) {
        Bundle b = new Bundle();
        b.putString(MODE, p.getString(MODE, IME));
        b.putString("service", p.getString("service", ""));
        b.putString("language", p.getString("language", ""));
        b.putInt("duration", seconds(p.getInt("duration", 30)));
        b.putBoolean("confirm", p.getBoolean("confirm", false));
        return b;
    }
}
