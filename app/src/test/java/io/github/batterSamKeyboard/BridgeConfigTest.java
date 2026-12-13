package io.github.batterSamKeyboard;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class BridgeConfigTest {
    private static final String MIC = BridgeConfig.SAMSUNG + ":id/voice_input";
    private static final String TARGET = "example.voice/.Ime";

    @Test
    public void exactResourceBeatsSameTextOnAnotherView() {
        assertTrue(BridgeConfig.matches(MIC, MIC, "语音输入"));
        assertFalse(BridgeConfig.matches(MIC, "", MIC));
    }

    @Test
    public void descriptionMustMatchFully() {
        assertTrue(BridgeConfig.matches("语音输入", "", new StringBuilder("语音输入")));
        assertFalse(BridgeConfig.matches("语音", "", "语音输入"));
        assertFalse(BridgeConfig.matches("语音输入", "", null));
        assertFalse(BridgeConfig.matches("", "", ""));
    }

    @Test
    public void routesOnlyWhenEnabledAndConfigured() {
        assertTrue(BridgeConfig.canAttempt(true, TARGET, MIC));
        assertTrue(BridgeConfig.canAttempt(true, BridgeConfig.PICKER, MIC));
        assertFalse(BridgeConfig.canAttempt(false, TARGET, MIC));
        assertFalse(BridgeConfig.canAttempt(true, "", MIC));
        assertFalse(BridgeConfig.canAttempt(true, TARGET, ""));
        assertFalse(BridgeConfig.canAttempt(true, TARGET, BridgeConfig.SAMSUNG + ":id/"));
        assertFalse(BridgeConfig.canAttempt(true, BridgeConfig.SAMSUNG + "/.Ime", MIC));
    }

    @Test
    public void samsungPackageMustBeExact() {
        assertTrue(BridgeConfig.isSamsungActive(BridgeConfig.SAMSUNG + "/.Ime"));
        assertFalse(BridgeConfig.isSamsungActive(BridgeConfig.SAMSUNG + ".other/.Ime"));
        assertFalse(BridgeConfig.isSamsungActive(null));
    }
}
