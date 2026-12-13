package io.github.batterSamKeyboard;

import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.RequestBody;

final class SpeechApi {
    static byte[] wav(byte[] samples) {
        int rate = SpeechConfig.RATE;
        ByteBuffer buffer = ByteBuffer.allocate(44 + samples.length).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + samples.length);
        buffer.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        buffer.putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2);
        buffer.putShort((short) 2).putShort((short) 16);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(samples.length).put(samples);
        return buffer.array();
    }

    static Request request(String mode, String url, String secret, String language, String model,
                           byte[] pcm) throws JSONException {
        Request.Builder builder = new Request.Builder().url(url);
        if (SpeechConfig.MIMO.equals(mode)) builder.header("api-key", secret);
        else if (SpeechConfig.DOUBAO.equals(mode)) {
            builder.header("X-Api-Key", secret).header("X-Api-Resource-Id", "volc.bigasr.auc_turbo")
                    .header("X-Api-Request-Id", UUID.randomUUID().toString()).header("X-Api-Sequence", "-1");
        } else if (!secret.isEmpty()) builder.header("Authorization", "Bearer " + secret);
        if (SpeechConfig.REALTIME.equals(mode)) return builder.build();
        byte[] audio = wav(pcm);
        if (SpeechConfig.DEEPSEEK.equals(mode) || SpeechConfig.OPENAI.equals(mode)) {
            MultipartBody.Builder parts = new MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("file", "speech.wav", RequestBody.create(audio, MediaType.get("audio/wav")));
            if (SpeechConfig.OPENAI.equals(mode)) {
                parts.addFormDataPart("model", model);
                if (!language.isEmpty()) parts.addFormDataPart("language", language);
            }
            return builder.post(parts.build()).build();
        }
        String data = Base64.encodeToString(audio, Base64.NO_WRAP);
        JSONObject json = new JSONObject();
        if (SpeechConfig.DOUBAO.equals(mode)) {
            JSONObject clip = new JSONObject().put("data", data);
            if (!language.isEmpty()) clip.put("language", language);
            json.put("audio", clip).put("user", new JSONObject().put("uid", "samglass"))
                    .put("request", new JSONObject().put("model_name", "bigmodel"));
        } else {
            JSONObject part = new JSONObject().put("type", "input_audio")
                    .put("input_audio", new JSONObject().put("data", "data:audio/wav;base64," + data));
            JSONObject user = new JSONObject().put("role", "user").put("content", new JSONArray().put(part));
            json.put("model", SpeechConfig.MIMO.equals(mode) ? "mimo-v2.5-asr" : "qwen3-asr-flash")
                    .put("messages", new JSONArray().put(user)).put("stream", false);
            if (!language.isEmpty()) json.put("asr_options", new JSONObject().put("language", language));
        }
        return builder.post(RequestBody.create(json.toString(), MediaType.get("application/json"))).build();
    }

    static String text(String mode, String payload) throws JSONException {
        JSONObject json = new JSONObject(payload);
        return switch (mode) {
            case SpeechConfig.DOUBAO -> json.getJSONObject("result").getString("text");
            case SpeechConfig.QWEN, SpeechConfig.MIMO ->
                    json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
            default -> json.getString("text");
        };
    }
}
