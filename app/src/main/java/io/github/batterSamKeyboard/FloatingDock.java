package io.github.batterSamKeyboard;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.tabs.TabLayout;

import dev.oneuiproject.oneui.widget.BottomTabLayout;

/** Centered four-tab navigation above the scrolling content. */
final class FloatingDock extends FrameLayout {
    private static final PathInterpolator MOTION = new PathInterpolator(.2f, 0f, 0f, 1f);
    private final Surface surface;
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean compact;
    private int distance;

    FloatingDock(Context context, View content) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
        // The tablet renderer clips child elevation at the capsule bounds. Draw
        // the shadow on the parent so the falloff has room on all sides.
        setWillNotDraw(false);
        shadow.setColor(context.getColor(R.color.dock_base));
        shadow.setShadowLayer(dp(8), 0, dp(3), 0x38081224);
        surface = new Surface(context, content);
        addView(surface, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private int dp(int value) { return OneUi.dp(getContext(), value); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.min(dp(386), MeasureSpec.getSize(widthSpec));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float radius = surface.getHeight() / 2f;
        canvas.drawRoundRect(surface.getLeft(), surface.getTop(), surface.getRight(), surface.getBottom(),
                radius, radius, shadow);
    }

    void showPage(int index) {
        surface.moveTo(index);
        distance = 0;
        setCompact(false);
    }

    void onScroll(int y, int change, boolean atEnd) {
        surface.invalidate();
        if (!isShown() || y <= 0 || atEnd || !ValueAnimator.areAnimatorsEnabled()) {
            distance = 0;
            setCompact(false);
            return;
        }
        if (Integer.signum(change) != Integer.signum(distance)) distance = 0;
        distance += change;
        if (Math.abs(distance) >= dp(18)) {
            setCompact(distance > 0);
            distance = 0;
        }
    }

    private void setCompact(boolean value) {
        if (compact == value) return;
        compact = value;
        float scale = value ? .92f : 1f;
        animate().scaleX(scale).scaleY(scale).translationY(value ? dp(4) : 0)
                .setDuration(220).setInterpolator(MOTION).start();
    }

    void refreshGlass() { surface.invalidate(); }

    private static final class Surface extends FrameLayout {
        private final View content;
        private final BottomTabLayout tabs;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF pill = new RectF();
        private final Rect bounds = new Rect();
        private final int base, rim, selected;
        private final float unit;
        private int page;
        private float position;
        private ValueAnimator slide;
        private Backdrop backdrop;

        Surface(Context context, View content) {
            super(context);
            this.content = content;
            unit = getResources().getDisplayMetrics().density;
            base = context.getColor(R.color.dock_base);
            rim = context.getColor(R.color.dock_rim);
            selected = context.getColor(R.color.dock_selected);
            setWillNotDraw(false);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), view.getHeight() / 2f);
                }
            });

            int inset = OneUi.dp(context, 5);
            setPadding(inset, 0, inset, 0);
            tabs = (BottomTabLayout) LayoutInflater.from(context).inflate(R.layout.floating_tabs, this, false);
            // The upstream footer starts in scrollable mode. Four fixed targets must
            // occupy the entire pill even on the very first layout pass.
            tabs.setTabMode(TabLayout.MODE_FIXED);
            tabs.setTabGravity(TabLayout.GRAVITY_FILL);
            tabs.setBackground(null);
            int active = context.getColor(R.color.dock_active);
            int idle = context.getColor(R.color.dock_idle);
            tabs.setTabTextColors(idle, active);
            tabs.setTabIconTint(new ColorStateList(new int[][]{{android.R.attr.state_selected}, {}},
                    new int[]{active, idle}));
            addView(tabs);
        }

        void moveTo(int index) {
            invalidate();
            if (page == index) return;
            page = index;
            if (slide != null) slide.cancel();
            if (!isShown() || !isLaidOut() || !ValueAnimator.areAnimatorsEnabled()) {
                position = index;
                return;
            }
            slide = ValueAnimator.ofFloat(position, index);
            slide.setInterpolator(MOTION);
            slide.setDuration(260);
            slide.addUpdateListener(animation -> {
                position = (float) animation.getAnimatedValue();
                invalidate();
            });
            slide.start();
        }

        private void tabBounds(ViewGroup strip, int index) {
            View tab = strip.getChildAt(index);
            tab.getDrawingRect(bounds);
            offsetDescendantRectToMyCoords(tab, bounds);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            // SESL computes the final tab margins after measuring its parent.
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float h = getHeight();
            float w = getWidth();
            boolean blur = false;
            if (Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated() && content.isLaidOut()) {
                if (backdrop == null) backdrop = new Backdrop(unit);
                backdrop.draw(canvas, content, this);
                blur = true;
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ColorUtils.setAlphaComponent(base, blur ? 196 : 252));
            canvas.drawRoundRect(0, 0, w, h, h / 2, h / 2, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(rim);
            paint.setStrokeWidth(unit);
            float edge = unit / 2;
            canvas.drawRoundRect(edge, edge, w - edge, h - edge, h / 2, h / 2, paint);
            int count = tabs.getTabCount();
            if (count == 0 || !(tabs.getChildAt(0) instanceof ViewGroup strip)
                    || strip.getChildCount() < count) return;
            int left = Math.min((int) position, count - 1);
            int right = Math.min(left + 1, count - 1);
            float fraction = position - left;
            tabBounds(strip, left);
            float start = bounds.exactCenterX();
            float width = bounds.width();
            tabBounds(strip, right);
            float x = start + (bounds.exactCenterX() - start) * fraction;
            float half = Math.min((width + (bounds.width() - width) * fraction) / 2, unit * 46);
            x = Math.max(half + unit * 5, Math.min(w - half - unit * 5, x));
            pill.set(x - half, unit * 5, x + half, h - unit * 5);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(selected);
            canvas.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, paint);
        }

        @Override protected void onDetachedFromWindow() {
            if (slide != null) slide.cancel();
            position = page;
            backdrop = null;
            super.onDetachedFromWindow();
        }
    }

    // Record only the strip behind the dock, never the dock itself or any other window.
    @RequiresApi(31)
    private static final class Backdrop {
        private final RenderNode layer = new RenderNode("SamGlass dock");
        private final int[] source = new int[2], target = new int[2];

        Backdrop(float density) {
            float radius = density * 15;
            layer.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        }

        void draw(Canvas canvas, View content, View surface) {
            content.getLocationInWindow(source);
            surface.getLocationInWindow(target);
            layer.setPosition(0, 0, surface.getWidth(), surface.getHeight());
            Canvas recording = layer.beginRecording();
            try {
                recording.translate(source[0] - target[0], source[1] - target[1]);
                content.draw(recording);
            } finally {
                layer.endRecording();
            }
            canvas.drawRenderNode(layer);
        }
    }
}
