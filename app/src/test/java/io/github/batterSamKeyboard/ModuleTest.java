package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import com.sohu.inputmethod.engine.IMEInterface;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.util.Collections;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ModuleTest {
    private final Context c = RuntimeEnvironment.getApplication();

    @Test public void slidersRespectStoredAlphaAndAllowZero() {
        ModuleConfig.prefs(c).edit().putInt("keys", 294).putInt("tint", -2)
                .putInt("radius", 57).putInt("blur", 0).apply();
        Bundle b = ModuleConfig.read(c);
        assertEquals(255, b.getInt("keys"));
        assertEquals(0, b.getInt("tint"));
        assertEquals(48, b.getInt("radius"));
        assertEquals(0, b.getInt("blur"));
        assertFalse(b.getBoolean("glass"));
        assertTrue(b.getBoolean("stroke"));
    }

    @Test public void joinedBackgroundUsesOnlyOuterCornersUntilAnInnerCornerIsSet() {
        SharedPreferences prefs = ModuleConfig.prefs(c);
        prefs.edit().putInt("topUpper", 17).putInt("bottomLower", 9).apply();
        Bundle b = ModuleConfig.read(c);
        assertTrue(Corners.merge(b, "top"));
        assertTrue(Corners.merge(b, "bottom"));
        assertArrayEquals(new float[]{34,34,34,34,18,18,18,18},
                Corners.pixels(b, "body", 2, true, true), 0f);
        prefs.edit().putInt("bodyMode", 2).putInt("bodyCornerTR", 7).apply();
        b = ModuleConfig.read(c);
        assertFalse(Corners.merge(b, "top"));
        assertTrue(Corners.merge(b, "bottom"));
        assertEquals(7, b.getInt("bodyCornerTR"));
        prefs.edit().putBoolean("rounding", false).apply();
        assertArrayEquals(new float[8], Corners.pixels(ModuleConfig.read(c), "body", 1, true, true), 0f);
        prefs.edit().putBoolean("rounding", true).putInt("bodyMode", 0).putInt("bodyAll", 33).apply();
        assertEquals(33, ModuleConfig.read(c).getInt("bodyCornerBL"));
        prefs.edit().putInt("bodyMode", 2).apply();
        assertEquals(7, ModuleConfig.read(c).getInt("bodyCornerTR"));
    }

    @Test public void candidateBackgroundTracksRebindingAndRestoresOnPressAndDisable() {
        android.view.View tile = new android.view.View(c);
        CandidateLayer layer = new CandidateLayer();
        tile.setBackgroundColor(0xff30241a);
        layer.apply(tile, true);
        assertEquals(0, tile.getBackground().getAlpha());
        tile.setBackgroundColor(0xcc425265);
        layer.apply(tile, true);
        assertEquals(0, tile.getBackground().getAlpha());
        tile.setPressed(true);
        layer.apply(tile, true);
        assertEquals(0xcc425265, ((android.graphics.drawable.ColorDrawable) tile.getBackground()).getColor());
        tile.setPressed(false);
        layer.apply(tile, true);
        layer.apply(tile, false);
        assertEquals(204, tile.getBackground().getAlpha());
    }

    @Test public void scrollContentExtendsUnderKeyboardButEditorStaysVisible() {
        ImeScrollView scroll = new ImeScrollView(c);
        scroll.layout(0, 0, 500, 1000);
        scroll.setImeInset(400);
        assertFalse(scroll.getClipToPadding());
        assertEquals(400, scroll.getPaddingBottom());
        assertTrue(scroll.computeScrollDeltaToGetChildRectOnScreen(new android.graphics.Rect(0, 700, 300, 800)) >= 200);
        scroll.setImeInset(0);
        assertEquals(0, scroll.getPaddingBottom());
    }

    @Test public void panelSurfacesAreScopedAndRestoreAfterRecycling() {
        assertTrue(PanelLayer.matches("clipboardPanel", true));
        assertTrue(PanelLayer.matches("expression_board_area", true));
        assertTrue(PanelLayer.matches("item_clipboard_layout", true));
        assertFalse(PanelLayer.matches("contentPanel", false));
        assertFalse(PanelLayer.matches("item_clipboard_text", true));
        assertFalse(PanelLayer.matches("item_clipboard_image", true));
        android.view.View panel = new android.view.View(c);
        PanelLayer layer = new PanelLayer();
        android.graphics.drawable.GradientDrawable original = new android.graphics.drawable.GradientDrawable();
        original.setAlpha(197);
        panel.setBackground(original);
        layer.update(panel, 0);
        assertEquals(0, original.getAlpha());
        assertEquals(1f, panel.getAlpha(), 0f);
        panel.setBackgroundColor(0xff432100);
        layer.update(panel, 0);
        assertEquals(197, original.getAlpha());
        assertEquals(0, panel.getBackground().getAlpha());
        layer.restore();
        assertEquals(255, panel.getBackground().getAlpha());
    }

    @Test public void appearanceCacheDoesNotExposeDictionaryOrSessionState() {
        ModuleConfig.prefs(c).edit().putString("items", "private").putLong("probe", 5)
                .putInt("keys", 170).putBoolean("glass", true).apply();
        Bundle style = ModuleConfig.appearance(ModuleConfig.prefs(c));
        assertTrue(style.getBoolean("glass"));
        assertEquals(170, style.getInt("keys"));
        assertFalse(style.containsKey("items"));
        assertFalse(style.containsKey("probe"));
    }

    @Test public void expandedToolbarRestoresKeysWithoutOverridingHostChanges() {
        android.view.View keys = new android.view.View(c);
        keys.setAlpha(.75f);
        ToolbarMenu menu = new ToolbarMenu();
        menu.conceal(keys, true);
        menu.conceal(keys, true);
        assertEquals(0f, keys.getAlpha(), 0f);
        menu.conceal(keys, false);
        assertEquals(.75f, keys.getAlpha(), 0f);
        menu.conceal(keys, true);
        keys.setAlpha(.5f);
        menu.conceal(keys, false);
        assertEquals(.5f, keys.getAlpha(), 0f);
        assertNull(ToolbarMenu.container(keys));
    }

    @Test public void fileNamesCannotInjectExtraEntries() throws Exception {
        assertEquals("地铁；测试", DictionaryStore.name("地铁;测试.SCEL"));
        assertThrows(IOException.class, () -> DictionaryStore.name("空.txt"));
        assertThrows(IOException.class, () -> DictionaryStore.name(".scel"));
    }

    @Test public void failedCompileRollsBackAndDisablingRestoresExistingDictionary() throws Exception {
        SharedPreferences p = c.getSharedPreferences(c.getPackageName() + "_preferences", 0);
        String enabled = "地铁(90001);保留(132630);";
        p.edit().putString("pre_cell_enabled", enabled).putString("pre_cell_installed", "90001;132630;").apply();
        File dir = new File(c.getDataDir(), "app_sogoudb/celldict");
        assertTrue(dir.mkdirs());
        File file = new File(dir, "90001.scel");
        assertTrue(file.createNewFile());
        assertTrue(new File(dir, "132630.scel").createNewFile());
        ModuleConfig.prefs(c).edit().putBoolean("dictionary", true)
                .putStringSet("excluded", Collections.singleton("90001")).apply();
        IMEInterface.result = -1;
        assertFalse(CellSync.sync(c, ModuleConfig.read(c)).getBoolean("ok"));
        assertEquals(enabled, p.getString("pre_cell_enabled", ""));
        IMEInterface.result = 0;
        assertTrue(CellSync.sync(c, ModuleConfig.read(c)).getBoolean("ok"));
        assertEquals(1, IMEInterface.count);
        assertEquals("保留(132630);", p.getString("pre_cell_enabled", ""));
        assertTrue(file.exists());
        ModuleConfig.prefs(c).edit().putBoolean("dictionary", false).apply();
        assertTrue(CellSync.sync(c, ModuleConfig.read(c)).getBoolean("ok"));
        assertEquals(2, IMEInterface.count);
        assertTrue(p.getString("pre_cell_enabled", "").contains("地铁(90001);"));
        assertEquals("90001;132630;", p.getString("pre_cell_installed", ""));
    }
}
