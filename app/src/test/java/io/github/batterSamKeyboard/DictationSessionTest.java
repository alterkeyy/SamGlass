package io.github.batterSamKeyboard;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DictationSessionTest {
    private static final String IME = "example.voice/.Ime";
    private static final String EDITOR = "example.notes";

    @Test
    public void manualSwitchHasNoPendingRequest() {
        assertFalse(new DictationSession().consume(IME, EDITOR, 100));
    }

    @Test
    public void sessionRequiresExpectedImeAndEditorAndIsSingleUse() {
        DictationSession session = new DictationSession();
        session.arm(IME, EDITOR, 100);
        assertFalse(session.consume(IME, "example.other", 110));
        assertFalse(session.consume("example.other/.Ime", EDITOR, 120));
        assertTrue(session.consume(IME, EDITOR, 130));
        assertFalse(session.consume(IME, EDITOR, 140));
    }

    @Test
    public void oldRequestExpires() {
        DictationSession session = new DictationSession();
        session.arm(IME, EDITOR, 100);
        assertFalse(session.consume(IME, EDITOR, 100 + DictationSession.LIFETIME_MS));
    }
}
