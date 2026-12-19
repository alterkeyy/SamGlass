package io.github.batterSamKeyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReturnSessionTest {
    private static final String SAMSUNG = BridgeConfig.SAMSUNG + "/.service.HoneyBoardService";
    private static final String TARGET = "com.tencent.chatterfly.input/.service.AndroidIME";
    private final ReturnSession session = new ReturnSession();

    @Test public void acceptsOtherFixedKeyboardsButNeverSamsungOrPicker() {
        String other = "other.keyboard/.VoiceService";
        session.begin(SAMSUNG, other, 0);
        assertEquals(SAMSUNG, session.take(other, other, 1));
        assertFalse(ReturnSession.supported(SAMSUNG));
        assertFalse(ReturnSession.supported(BridgeConfig.PICKER));
        assertFalse(ReturnSession.supported(null));
    }

    @Test public void automaticSwitchCanBeClaimedOnlyOnce() {
        assertNull(session.take(TARGET, TARGET, 0));
        session.begin(SAMSUNG, TARGET, 100);
        assertEquals(SAMSUNG, session.take(TARGET, TARGET, 500));
        assertNull(session.take(TARGET, TARGET, 600));
    }

    @Test public void rejectsManualExpiredCancelledAndChangedTargets() {
        session.begin("another/.IME", TARGET, 0);
        assertNull(session.take(TARGET, TARGET, 100));
        session.begin(SAMSUNG, TARGET, 0);
        assertNull(session.take(TARGET, TARGET, 13000));
        session.begin(SAMSUNG, TARGET, 0);
        session.clear();
        assertNull(session.take(TARGET, TARGET, 300));
        session.begin(SAMSUNG, TARGET, 0);
        assertNull(session.take(TARGET, BridgeConfig.PICKER, 300));
        session.begin(SAMSUNG, TARGET, 0);
        assertNull(session.take("another/.IME", TARGET, 300));
        assertFalse(ReturnSession.supported(BridgeConfig.PICKER));
    }

    @Test public void onlyKeyboardHandoffsHoldTheEditorLayout() {
        assertTrue(ReturnSession.isHandoff(SAMSUNG, TARGET));
        assertTrue(ReturnSession.isHandoff(TARGET, SAMSUNG));
        assertFalse(ReturnSession.isHandoff(TARGET, TARGET));
        assertFalse(ReturnSession.isHandoff(SAMSUNG, SAMSUNG));
        assertFalse(ReturnSession.isHandoff(null, SAMSUNG));
        assertFalse(ReturnSession.isHandoff(TARGET, "another/.IME"));
    }

    @Test public void delayIsBoundedAndAllowsImmediateReturn() {
        assertEquals(0, ReturnSession.delay(-50));
        assertEquals(150, ReturnSession.delay(ReturnSession.DEFAULT_DELAY));
        assertEquals(1500, ReturnSession.delay(2500));
    }
}
