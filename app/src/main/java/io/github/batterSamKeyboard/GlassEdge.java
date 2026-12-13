package io.github.batterSamKeyboard;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;

final class GlassEdge extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path edge = new Path();

    static Drawable layer(Drawable d, String name, View v) {
        if (d == null) return null;
        d = d.getCurrent();
        if (d instanceof LayerDrawable layers) {
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (name.equals(Glass.name(v, layers.getId(i)))) return layers.getDrawable(i);
            }
        }
        return d;
    }

    static int color(Drawable d, int fallback) {
        if (d instanceof ColorDrawable c) return c.getColor();
        if (d instanceof GradientDrawable g && g.getColor() != null) {
            return g.getColor().getColorForState(g.getState(), g.getColor().getDefaultColor());
        }
        return fallback;
    }

    GlassEdge(View view, Drawable shape, int theme) {
        float density = view.getResources().getDisplayMetrics().density;
        float width = Math.max(1f, density * .48f);
        Rect bounds = new Rect(0, 0, view.getWidth(), view.getHeight());
        setBounds(bounds);
        float corner = 0;
        float[] radii = null;
        if (shape != null) {
            if (!shape.getBounds().isEmpty()) bounds.set(shape.getBounds());
            Outline outline = new Outline();
            shape.getOutline(outline);
            Rect visual = new Rect();
            if (outline.getRect(visual) && !visual.isEmpty()) bounds.set(visual);
            corner = outline.getRadius();
            if (shape instanceof GradientDrawable gradient) {
                corner = gradient.getCornerRadius();
                radii = gradient.getCornerRadii();
            }
        }
        RectF box = new RectF(bounds);
        float inset = width / 2;
        box.inset(inset, inset);
        if (box.isEmpty()) return;
        if (radii == null) {
            float radius = Math.max(0, corner - inset);
            edge.addRoundRect(box, radius, radius, Path.Direction.CW);
        } else {
            radii = radii.clone();
            for (int i = 0; i < radii.length; i++) radii[i] = Math.max(0, radii[i] - inset);
            edge.addRoundRect(box, radii, Path.Direction.CW);
        }

        // Measure the highlight against the short side so a space bar and a letter
        // key reflect the same light. Shaders are built once, never during draw().
        float luminance = Color.luminance(theme);
        int light = mix(theme, 255, Math.round(108 + 78 * luminance));
        int shadow = mix(theme, 0, Math.round(48 + 46 * luminance));
        Shader rim = new LinearGradient(0, box.top, 0, box.bottom,
                new int[]{light, mix(theme, 255, 35), mix(theme, 255, 22), shadow},
                new float[]{0, .20f, .68f, 1}, Shader.TileMode.CLAMP);
        float span = Math.min(box.width(), box.height());
        Shader keyLight = glint(box.left, box.top, span * .83f, mix(theme, 255, 142));
        Shader bounce = glint(box.right, box.bottom, span * .61f, mix(theme, 255, 76));
        Shader reflection = new ComposeShader(keyLight, bounce, PorterDuff.Mode.SRC_OVER);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setShader(new ComposeShader(rim, reflection, PorterDuff.Mode.SRC_OVER));
    }

    private static Shader glint(float x, float y, float span, int color) {
        return new RadialGradient(x, y, span, new int[]{color, color & 0x00ffffff},
                null, Shader.TileMode.CLAMP);
    }

    private static int mix(int base, int channel, int alpha) {
        return Color.argb(alpha, (Color.red(base) + 3 * channel) / 4,
                (Color.green(base) + 3 * channel) / 4, (Color.blue(base) + 3 * channel) / 4);
    }

    @Override public void draw(Canvas canvas) {
        canvas.drawPath(edge, paint);
    }

    @Override public int getAlpha() { return paint.getAlpha(); }

    @Override public void setAlpha(int alpha) {
        if (paint.getAlpha() == alpha) return;
        paint.setAlpha(alpha);
        invalidateSelf();
    }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
