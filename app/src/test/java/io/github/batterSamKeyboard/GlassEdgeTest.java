package io.github.batterSamKeyboard;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlassEdgeTest {
    @Test public void reflectionStaysInsideThemeBoundsAndDoesNotAlterCorners() {
        View key = new View(RuntimeEnvironment.getApplication());
        key.layout(0, 0, 200, 80);
        GradientDrawable shape = new GradientDrawable();
        shape.setBounds(10, 8, 190, 72);
        float[] radii = {12,12,9,9,8,8,6,6};
        shape.setCornerRadii(radii);
        GlassEdge edge = new GlassEdge(key, shape, 0xff31231c);
        Bitmap pixels = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(pixels);
        edge.setAlpha(128);
        edge.draw(canvas);
        assertArrayEquals(radii, shape.getCornerRadii(), 0f);
        assertEquals(0, pixels.getPixel(100, 40));
        assertEquals(0, pixels.getPixel(9, 40));
        assertEquals(0, pixels.getPixel(100, 7));
        assertTrue(Color.alpha(pixels.getPixel(26, 8)) > Color.alpha(pixels.getPixel(100, 8)));
        assertTrue(Color.alpha(pixels.getPixel(100, 8)) > 0);
        pixels.eraseColor(Color.TRANSPARENT);
        edge.setAlpha(0);
        edge.draw(canvas);
        assertEquals(0, pixels.getPixel(26, 8));
    }
}
