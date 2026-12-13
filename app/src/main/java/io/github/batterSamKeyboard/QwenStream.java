package io.github.batterSamKeyboard;

import android.util.Base64;
import org.json.JSONObject;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/** One manual utterance. Partial text is only for display, never committed. */
final class QwenStream extends WebSocketListener {
    private final String language;
    private final Consumer<String> preview;
    private final CountDownLatch ready = new CountDownLatch(1);
    private final CountDownLatch complete = new CountDownLatch(1);
    private volatile WebSocket socket;
    private volatile String transcript;
    private volatile boolean stopped;

    QwenStream(String language, Consumer<String> preview) {
        this.language = language;
        this.preview = preview;
    }

    void connect(OkHttpClient client, Request request) throws Exception {
        if (stopped) throw new IOException();
        socket = client.newWebSocket(request, this);
        if (!ready.await(15, TimeUnit.SECONDS) || stopped) throw new IOException();
    }

    private static JSONObject event(String type) throws Exception {
        return new JSONObject().put("type", type).put("event_id", UUID.randomUUID().toString());
    }

    void append(byte[] buf, int n) throws Exception {
        if (stopped || !socket.send(event("input_audio_buffer.append")
                .put("audio", Base64.encodeToString(buf, 0, n, Base64.NO_WRAP)).toString())) throw new IOException();
    }

    String finish() throws Exception {
        if (stopped || !socket.send(event("input_audio_buffer.commit").toString())
                || !complete.await(35, TimeUnit.SECONDS) || transcript == null) throw new IOException();
        return transcript;
    }

    void close() {
        stopped = true;
        ready.countDown();
        complete.countDown();
        if (socket != null) {
            if (transcript == null) socket.cancel();
            else socket.close(1000, "done");
        }
    }

    @Override public void onOpen(WebSocket ws, Response response) {
        try {
            JSONObject transcription = new JSONObject();
            if (!language.isEmpty()) transcription.put("language", language);
            JSONObject session = new JSONObject().put("input_audio_format", "pcm")
                    .put("sample_rate", SpeechConfig.RATE).put("turn_detection", JSONObject.NULL)
                    .put("input_audio_transcription", transcription);
            if (stopped || !ws.send(event("session.update").put("session", session).toString())) close();
        } catch (Exception failure) { close(); }
    }

    @Override public void onMessage(WebSocket ws, String raw) {
        if (stopped) return;
        try {
            JSONObject json = new JSONObject(raw);
            switch (json.optString("type")) {
                case "session.updated" -> ready.countDown();
                case "conversation.item.input_audio_transcription.text" ->
                        preview.accept(json.optString("text") + json.optString("stash"));
                case "conversation.item.input_audio_transcription.completed" -> {
                    transcript = json.getString("transcript");
                    ws.send(event("session.finish").toString());
                    complete.countDown();
                }
                case "error", "conversation.item.input_audio_transcription.failed" -> close();
            }
        } catch (Exception e) { close(); }
    }

    @Override public void onFailure(WebSocket ws, Throwable t, Response response) { close(); }
    @Override public void onClosed(WebSocket ws, int code, String reason) { close(); }
}
