package io.github.batterSamKeyboard;

import android.content.Context;
import android.text.InputType;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SpeechApiTest {
    @Test public void pcmIsWrappedInMonoWav() {
        byte[] wav = SpeechApi.wav(new byte[3200]);
        ByteBuffer header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(3244, wav.length);
        assertEquals(1, header.getShort(22));
        assertEquals(16000, header.getInt(24));
        assertEquals(16, header.getShort(34));
        assertEquals(3200, header.getInt(40));
    }

    @Test public void shortAudioProvidersUseTheirOwnWireFormats() throws Exception {
        OkHttpClient client = new OkHttpClient();
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            for (String mode : new String[]{SpeechConfig.QWEN, SpeechConfig.MIMO, SpeechConfig.DOUBAO,
                    SpeechConfig.DEEPSEEK, SpeechConfig.OPENAI}) {
                boolean chat = mode.equals(SpeechConfig.QWEN) || mode.equals(SpeechConfig.MIMO);
                boolean doubao = mode.equals(SpeechConfig.DOUBAO);
                String answer = chat ? "{\"choices\":[{\"message\":{\"content\":\"测试\"}}]}"
                        : doubao ? "{\"result\":{\"text\":\"测试\"}}" : "{\"text\":\"测试\"}";
                server.enqueue(new MockResponse().setBody(answer));
                Request request = SpeechApi.request(mode, server.url("/speech").toString(),
                        "fixture", "zh", "whisper-1", new byte[3200]);
                try (Response response = client.newCall(request).execute()) {
                    assertEquals("测试", SpeechApi.text(mode, response.body().string()));
                }
                RecordedRequest recorded = server.takeRequest(2, TimeUnit.SECONDS);
                assertNotNull(recorded);
                assertEquals("POST", recorded.getMethod());
                String body = recorded.getBody().readUtf8();
                if (doubao) {
                    assertEquals("volc.bigasr.auc_turbo", recorded.getHeader("X-Api-Resource-Id"));
                    assertEquals("fixture", recorded.getHeader("X-Api-Key"));
                    assertTrue(new JSONObject(body).getJSONObject("audio").getString("data").startsWith("UklGR"));
                } else if (chat) {
                    assertTrue(new JSONObject(body).getJSONArray("messages").getJSONObject(0)
                            .getJSONArray("content").getJSONObject(0).getJSONObject("input_audio")
                            .getString("data").startsWith("data:audio/wav;base64,"));
                    if (mode.equals(SpeechConfig.MIMO)) assertEquals("fixture", recorded.getHeader("api-key"));
                    else assertEquals("Bearer fixture", recorded.getHeader("Authorization"));
                } else {
                    assertTrue(body.contains("name=\"file\""));
                    assertTrue(body.contains("RIFF"));
                    assertEquals(mode.equals(SpeechConfig.OPENAI), body.contains("name=\"model\""));
                }
            }
        }
    }

    @Test public void keysAreBoundToEndpointAndExcludedFromRemotePreferences() {
        assertNotEquals(SpeechConfig.secretId("openai", false, "https://one.test/"),
                SpeechConfig.secretId("openai", false, "https://two.test/"));
        assertNotEquals(SpeechConfig.secretId("qwen", false, ""), SpeechConfig.secretId("qwen", true, ""));
        assertThrows(IllegalArgumentException.class, () -> SpeechConfig.url("openai", false, "http://host"));
        assertThrows(IllegalArgumentException.class, () -> SpeechConfig.url("openai", false, "https://a:b@test/"));
        assertThrows(IllegalArgumentException.class, () -> SpeechConfig.url("openai", false, "https://test/?key=abc"));
        Context c = RuntimeEnvironment.getApplication();
        SpeechConfig.local(c).edit().putString("key.mimo", "fixture").apply();
        assertFalse(SpeechConfig.publicSettings(SpeechConfig.local(c)).containsKey("key.mimo"));
        assertFalse(c.getSharedPreferences(BridgeConfig.FILE, 0).contains("key.mimo"));
        assertFalse(SpeechConfig.allowedService("io.github.mangi.eta"));
    }

    @Test public void realtimeWaitsForHandshakeAndUsesFinalTranscript() throws Exception {
        java.util.List<String> events = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.List<String> partials = new java.util.concurrent.CopyOnWriteArrayList<>();
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().withWebSocketUpgrade(new okhttp3.WebSocketListener() {
                @Override public void onMessage(okhttp3.WebSocket socket, String body) {
                    try {
                        JSONObject event = new JSONObject(body);
                        String type = event.getString("type");
                        events.add(type);
                        if (type.equals("session.update") && event.getJSONObject("session").isNull("turn_detection")) {
                            socket.send("{\"type\":\"session.updated\"}");
                        } else if (type.equals("input_audio_buffer.append") && !event.getString("audio").isEmpty()) {
                            socket.send("{\"type\":\"conversation.item.input_audio_transcription.text\",\"text\":\"语\",\"stash\":\"音\"}");
                        } else if (type.equals("input_audio_buffer.commit")) {
                            socket.send("{\"type\":\"conversation.item.input_audio_transcription.completed\",\"transcript\":\"语音识别\"}");
                        } else if (type.equals("session.finish")) socket.close(1000, "done");
                    } catch (Exception e) { socket.cancel(); }
                }
            }));
            server.start();
            QwenStream stream = new QwenStream("zh", partials::add);
            try {
                stream.connect(new OkHttpClient(), SpeechApi.request(SpeechConfig.REALTIME,
                        server.url("/realtime").toString(), "fixture", "zh", "", null));
                stream.append(new byte[3200], 3200);
                assertEquals("语音识别", stream.finish());
                assertEquals("语音", partials.get(0));
                assertEquals("session.update", events.get(0));
                assertEquals("input_audio_buffer.commit", events.get(2));
            } finally {
                stream.close();
            }
            assertThrows(java.io.IOException.class, () -> stream.append(new byte[20], 20));
        }
    }

    @Test public void directSpeechExcludesPasswordAndUnknownEditors() {
        assertFalse(DirectSpeech.allowed(InputType.TYPE_NULL));
        assertFalse(DirectSpeech.allowed(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD));
        assertFalse(DirectSpeech.allowed(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD));
        assertTrue(DirectSpeech.allowed(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
    }
}
