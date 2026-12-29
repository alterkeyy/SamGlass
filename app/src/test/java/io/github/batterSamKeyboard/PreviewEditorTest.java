package io.github.batterSamKeyboard;

import android.text.InputType;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class PreviewEditorTest {
    private static final String PREVIEW = "io.github.alterkeyy.samglass";
    private static final String FOCUS_A =
            "io.github.alterkeyy.samglass.preview:5e652eba-1b14-4b2a-aa76-2b305ab50680";
    private static final String FOCUS_B =
            "io.github.alterkeyy.samglass.preview:70b1b258-fec4-42d3-a2bf-3026a62cf01f";
    private static final String IME = "example.voice/.Ime";
    private static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;

    @Test
    public void previewKeyIdentifiesExactFieldAndFocusSession() {
        String key = PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_A);
        assertEquals(key, PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_A));
        assertNotEquals(key, PreviewEditor.key(PREVIEW, 124, TEXT, FOCUS_A));
        assertNotEquals(key, PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_B));
    }

    @Test
    public void rejectsOrdinaryUnknownAndProtectedEditorsBeforeArming() {
        assertNull(PreviewEditor.key("io.github.batterSamKeyboard", 123, TEXT, FOCUS_A));
        assertNull(PreviewEditor.key("example.notes", 123, TEXT, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 0, TEXT, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 123, TEXT, null));
        assertNull(PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_A + ",unrelated"));
        assertNull(PreviewEditor.key(PREVIEW, 123, InputType.TYPE_NULL, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 123,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 123,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 123,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, FOCUS_A));
        assertNull(PreviewEditor.key(PREVIEW, 123,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD, FOCUS_A));
    }

    @Test
    public void matchingTargetRequiresExplicitOptInAndFixedTarget() {
        assertFalse(BridgeConfig.canAutoStart(true, false, IME, "麦克风"));
        assertFalse(BridgeConfig.canAutoStart(false, true, IME, "麦克风"));
        assertFalse(BridgeConfig.canAutoStart(true, true, BridgeConfig.PICKER, "麦克风"));
        assertFalse(BridgeConfig.canAutoStart(true, true, IME, ""));
        assertTrue(BridgeConfig.canAutoStart(true, true, IME, "麦克风"));
    }

    @Test
    public void focusChangeAndPauseInvalidatePendingRequest() {
        String keyA = PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_A);
        String keyB = PreviewEditor.key(PREVIEW, 123, TEXT, FOCUS_B);
        DictationSession session = new DictationSession();
        session.arm(IME, keyA, 100);
        assertFalse(session.consume(IME, keyB, 101));
        session.clear();
        assertFalse(session.consume(IME, keyA, 102));
    }
}
