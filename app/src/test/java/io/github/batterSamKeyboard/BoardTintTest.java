package io.github.batterSamKeyboard;

import android.graphics.drawable.GradientDrawable;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardTintTest {
    @Test public void opacityDoesNotCompoundWithHostAlpha() {
        assertEquals(0xcc2a1b14, BoardTint.argb(0x002a1b14, 204));
        assertEquals(0xcc2a1b14, BoardTint.argb(0x802a1b14, 204));
        assertEquals(0x002a1b14, BoardTint.argb(0xff2a1b14, 0));
        assertEquals(0xff2a1b14, BoardTint.argb(0x802a1b14, 255));
    }

    @Test public void solidFillRestoresLatestHostAlphaAndLeavesGradientsAlone() {
        View view = new View(RuntimeEnvironment.getApplication());
        view.layout(0, 0, 400, 220);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(0xff2a1b14);
        assertTrue(BoardTint.isSolid(fill));
        BoardTint tint = new BoardTint();
        fill.setAlpha(0);
        tint.attach(view, fill, 0xff2a1b14, 204, new float[8], 10, 10);
        fill.setAlpha(220);
        tint.sync();
        assertEquals(0, fill.getAlpha());
        tint.detach(view);
        assertEquals(220, fill.getAlpha());
        fill.setColors(new int[]{0xff123456, 0xff987654});
        assertFalse(BoardTint.isSolid(fill));
    }
}
