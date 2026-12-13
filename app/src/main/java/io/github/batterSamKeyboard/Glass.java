package io.github.batterSamKeyboard;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Decorate Honeyboard's existing drawing surfaces. Never replace a key, listener or animator. */
final class Glass {
    private final Consumer<String> report;
    private final Map<View, Surface> surfaces = new IdentityHashMap<>();
    private final Map<View, ViewTreeObserver.OnGlobalLayoutListener> roots = new IdentityHashMap<>();
    private Bundle settings = new Bundle();
    private View keyboard;
    private int theme;

    private final ViewTreeObserver.OnPreDrawListener draw = () -> {
        try {
            // Resolve the theme before bars or keys, irrespective of identity-map order.
            boolean menuVisible = false;
            boolean alternateHeader = false;
            boolean baseVisible = false;
            boolean panelVisible = false;
            for (Surface s : surfaces.values()) {
                if (s.root == keyboard && s.expanded && s.view.isShown()) menuVisible = true;
                if (s.root == keyboard && s.alternateHeader && s.view.isShown()) alternateHeader = true;
                if (s.board && !s.expression && s.view.isShown()) {
                    s.update();
                    baseVisible = true;
                }
            }
            for (Surface s : surfaces.values()) {
                if (s.expression && s.view.isShown()) {
                    panelVisible = true;
                    if (s.covered != baseVisible) {
                        s.covered = baseVisible;
                        s.dirty = true;
                    }
                    s.update();
                }
            }
            for (Surface s : surfaces.values()) {
                if (s.underlay != null) {
                    boolean hide = s.baseContent ? panelVisible : s.typingArea ? menuVisible : alternateHeader;
                    s.underlay.conceal(s.view, hide && s.root == keyboard);
                } else if (!s.alternateHeader && !s.board) s.update();
            }
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
        return true;
    };

    Glass(Consumer<String> report) { this.report = report; }

    static String name(View view, int id) {
        if (id <= 0 || (id >>> 24) == 0) return "";
        try {
            return view.getResources().getResourceEntryName(id);
        } catch (Resources.NotFoundException ignored) {
            return "";
        }
    }

    void configure(View root, Bundle config) {
        if (!config.getBoolean("glass")) {
            clear();
            report.accept("三星键盘已连接 · 美化关闭");
            return;
        }
        if (keyboard != root) clear();
        if (roots.containsKey(root) && sameStyle(config)) {
            int strength = config.getInt("edgeStrength", 50);
            if (strength != settings.getInt("edgeStrength", 50)) {
                settings = config;
                for (Surface surface : surfaces.values()) {
                    if (surface.edge != null) surface.edge.setAlpha(Math.round(strength * 2.55f));
                }
            }
            return;
        }
        settings = config;
        keyboard = root;
        watch(root);
        for (Surface s : surfaces.values()) s.dirty = true;
        root.invalidate();
        for (View v : roots.keySet()) v.invalidate();
    }

    private boolean sameStyle(Bundle config) {
        for (String key : ModuleConfig.KEYS) {
            if (config.getInt(key) != settings.getInt(key)) return false;
        }
        return Corners.same(config, settings)
                && config.getBoolean("stroke") == settings.getBoolean("stroke")
                && config.getBoolean("top") == settings.getBoolean("top")
                && config.getBoolean("bottom") == settings.getBoolean("bottom");
    }

    void popup(View root) {
        if (keyboard != null && root != keyboard) watch(root);
    }

    private final View.OnAttachStateChangeListener attach = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) {}
        @Override public void onViewDetachedFromWindow(View v) { unwatch(v); }
    };

    private void watch(View root) {
        if (roots.containsKey(root)) return;
        ViewTreeObserver.OnGlobalLayoutListener layout = () -> scan(root);
        roots.put(root, layout);
        root.addOnAttachStateChangeListener(attach);
        root.getViewTreeObserver().addOnGlobalLayoutListener(layout);
        root.getViewTreeObserver().addOnPreDrawListener(draw);
        scan(root);
    }

    private void unwatch(View root) {
        ViewTreeObserver.OnGlobalLayoutListener listener = roots.remove(root);
        if (listener == null) return;
        root.removeOnAttachStateChangeListener(attach);
        ViewTreeObserver observer = root.getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnGlobalLayoutListener(listener);
            observer.removeOnPreDrawListener(draw);
        }
        surfaces.values().removeIf(s -> {
            if (s.root != root) return false;
            s.restore();
            return true;
        });
    }

    void clear() {
        for (View root : new ArrayList<>(roots.keySet())) unwatch(root);
        keyboard = null;
        theme = 0;
    }

    private void fail(Throwable e) {
        android.util.Log.w("SamGlass", "Glass disabled for this window", e);
        clear();
        report.accept("美化已回退 · " + e.getClass().getSimpleName());
    }

    private void scan(View root) {
        try {
            surfaces.values().removeIf(s -> {
                if (s.root != root || s.view.getRootView() == root) return false;
                s.restore();
                return true;
            });
            visit(root, root, false, false);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private void registerMenu(View root, View container) {
        if (container != null && !surfaces.containsKey(container)) {
            surfaces.put(container, new Surface(root, container, false, false, false, null,
                    false, true, "expanded_menu"));
        }
    }

    private void visit(View root, View v, boolean insideCandidates, boolean panel) {
        String id = name(v, v.getId());
        if (id.equals("bee_swarm_viewpager")) registerMenu(root, ToolbarMenu.container(v));
        if (id.equals("view_type_panel_container")) registerMenu(root, v);
        boolean expression = id.equals("layout_expression_root");
        panel |= expression;
        boolean panelLayer = !expression && (PanelLayer.matches(id, panel)
                || (panel && v.getParent() instanceof View parent && v instanceof ViewGroup
                    && name(parent, parent.getId()).equals("expression_board_area")));
        boolean candidateRoot = id.equals("candidate_view");
        boolean candidateLayer = insideCandidates && v.getClass().getName().endsWith(".candidate.view.CandidateView");
        boolean key = !insideCandidates && id.equals("key_view");
        if (!key && !insideCandidates && v instanceof ViewGroup) {
            for (Class<?> c = v.getClass(); c != null && c != ViewGroup.class; c = c.getSuperclass()) {
                if (c.getName().endsWith(".AbstractHoneyTeaKeyView")) { key = true; break; }
            }
        }
        boolean board = id.equals("layout_background") || expression;
        boolean frame = id.equals("layout_base_frame_root") || id.equals("layout_expression_holder_navigation_wrapper");
        String bar = switch (id) {
            case "honey_navigation_bar_background", "floating_handler" -> "bottom";
            case "expression_container", "beehive_primary_constraint_layout", "candidate_view", "toolbar_background_layout" -> "top";
            default -> null;
        };
        if (id.equals("layout_toolbar") || id.equals("layout_base_expression") || id.equals("layout_board_frame")
                || panelLayer || id.equals("layout_base_frame_wrapper") || id.equals("layout_honeyboard")
                || candidateLayer || key || board || frame || bar != null
                || id.equals("preview_layout") || id.equals("popup_root")
                || (v == root && root != keyboard)) {
            if (!surfaces.containsKey(v)) surfaces.put(v, new Surface(root, v, key, board, frame, bar, candidateLayer, panelLayer, id));
        }
        if (v instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) visit(root, group.getChildAt(i), insideCandidates || candidateRoot, panel);
        }
    }

    private final class Surface {
        final View root, view;
        final boolean key, board, frame, handle, shell;
        boolean floating;
        final String bar;
        final CandidateLayer candidate;
        final ToolbarMenu underlay;
        final boolean typingArea, expanded, alternateHeader;
        final PanelLayer panel;
        final boolean expression, tile, expressionFrame, baseContent;
        boolean covered;
        final android.graphics.Rect bounds = new android.graphics.Rect();
        android.graphics.Rect previousClip;
        int top, bottom;
        boolean cut;
        View blurRegion;
        ViewGroup blurParent;
        final NativeBlur blur = new NativeBlur();
        final ViewOutlineProvider rounded = new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline out) {
                Corners.outline(out, v.getWidth(), cut ? top : 0, cut ? height - bottom : v.getHeight(), radii);
            }
        };
        ViewOutlineProvider previous;
        boolean clipped, dirty = true;
        Drawable source, current, shape, originalBackground;
        GlassEdge edge;
        BoardTint boardTint;
        android.graphics.drawable.GradientDrawable barTint;
        boolean barApplied;
        int width, height, color, alpha, appliedAlpha, night;
        float[] radii;

        Surface(View root, View view, boolean key, boolean board, boolean frame, String bar, boolean candidateLayer, boolean panelLayer, String id) {
            expanded = id.equals("expanded_menu");
            alternateHeader = id.equals("layout_base_expression");
            typingArea = id.equals("layout_board_frame");
            baseContent = id.equals("layout_base_frame_wrapper");
            underlay = baseContent || typingArea || id.equals("layout_toolbar") ? new ToolbarMenu() : null;
            expression = id.equals("layout_expression_root");
            expressionFrame = id.equals("layout_expression_holder_navigation_wrapper");
            tile = id.equals("item_clipboard_layout");
            panel = panelLayer && !tile ? new PanelLayer() : null;
            this.root = root;
            this.view = view;
            this.key = key;
            this.board = board;
            this.frame = frame;
            shell = "layout_honeyboard".equals(id);
            handle = "floating_handler".equals(id);
            this.bar = bar;
            candidate = candidateLayer ? new CandidateLayer() : null;
        }

        private void updateShell() {
            Drawable next = view.getBackground();
            if (!dirty && current == next) return;
            restore();
            dirty = false;
            current = next;
            source = null;
            // Samsung swaps this layer for floating_active_bg while dragging or resizing.
            // Leave the active border, hit targets and the shell's padding intact.
            if (!floating || !(next instanceof android.graphics.drawable.LayerDrawable layers)) return;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (!"floating_inactive_bg".equals(name(view, layers.getId(i)))) continue;
                layers.mutate();
                source = layers.getDrawable(i);
                alpha = source.getAlpha();
                appliedAlpha = 0;
                source.setAlpha(0);
                break;
            }
        }

        void update() {
            if (view.getWidth() == 0 || view.getHeight() == 0 || !view.isAttachedToWindow()) return;
            if (panel != null) {
                panel.update(view, 0);
                return;
            }
            if (candidate != null) {
                candidate.apply(view, settings.getBoolean("top"));
                return;
            }
            if (tile && (view.isPressed() || view.isSelected() || view.isActivated()
                    || view.getBackground() instanceof android.graphics.drawable.RippleDrawable)) {
                if (!dirty || source != null) {
                    restore();
                    source = null;
                    dirty = true;
                }
                return;
            }
            boolean handleVisible = false;
            if (shell || board || "bottom".equals(bar)) {
                for (Surface s : surfaces.values()) {
                    if (s.handle && s.root == root && s.view.isShown() && s.view.getHeight() > 0) {
                        handleVisible = true;
                        break;
                    }
                }
            }
            if (floating != handleVisible) {
                dirty = true;
                floating = handleVisible;
            }
            if (shell) {
                updateShell();
                return;
            }
            if (bar != null && (!settings.getBoolean(bar) || ("bottom".equals(bar) && handle != floating))) {
                if (dirty) {
                    restore();
                    dirty = false;
                    source = null;
                }
                return;
            }
            int insetTop = 0, insetBottom = 0;
            if (board) {
                for (Surface s : surfaces.values()) {
                    if (s.bar == null || !s.view.isShown() || s.root != root || !settings.getBoolean(s.bar)) continue;
                    // The drag handle sits below layout_background. Neither it nor the
                    // system navigation bar should subtract height from a floating board.
                    if (floating && "bottom".equals(s.bar)) continue;
                    if (Corners.merge(settings, s.bar)) continue;
                    if ("top".equals(s.bar)) insetTop = Math.max(insetTop, s.view.getHeight());
                    else insetBottom = Math.max(insetBottom, s.view.getHeight());
                }
            }
            // The blur backend owns the ImageView background. It is never the theme image.
            Drawable next = board && !expression && view instanceof ImageView image
                    ? image.getDrawable() : view.getBackground();
            Drawable state = next == null ? null : next.getCurrent();
            int mode = view.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            int fallback = mode == Configuration.UI_MODE_NIGHT_YES ? 0xff24252a : 0xffeceef4;
            boolean changed = dirty || (bar == null && (source != next || current != state)) || width != view.getWidth()
                    || height != view.getHeight() || night != mode || top != insetTop || bottom != insetBottom
                    || ((key || tile) && shape != null && !bounds.equals(shape.getBounds()));
            Drawable layer = changed ? GlassEdge.layer(next, key ? "key_background" : "keyboard_background", view) : shape;
            int base = GlassEdge.color(layer, board || theme == 0 ? fallback : theme);
            boolean navigation = "bottom".equals(bar) && !handle;
            if (bar != null || expression) base = theme == 0 ? fallback : theme;
            if (expression && !covered && layer instanceof android.graphics.drawable.LayerDrawable layers
                    && layers.getNumberOfLayers() > 0) {
                base = GlassEdge.color(layers.getDrawable(0), base);
            }
            boolean solid = board && !expression && (next == null || BoardTint.isSolid(layer));
            if (solid && (layer == null || (base >>> 24) == 0)) {
                base = theme != 0 && (night == 0 || mode == night) ? theme : fallback;
            }
            if (!changed && base == color && solid == (boardTint != null)) {
                if (boardTint != null) boardTint.sync();
                return;
            }
            restore();
            dirty = false;
            night = mode;
            source = next;
            current = state;
            shape = layer;
            if (shape != null) bounds.set(shape.getBounds());
            top = insetTop;
            bottom = insetBottom;
            color = base;
            width = view.getWidth();
            height = view.getHeight();
            if (board && !expression && (top > 0 || bottom > 0) && height > top + bottom) {
                previousClip = view.getClipBounds();
                view.setClipBounds(new android.graphics.Rect(0, top, width, height - bottom));
                cut = true;
            }
            if (bar != null) {
                originalBackground = view.getBackground();
                barApplied = true;
                view.setBackground(null);
                if (!handle && Corners.merge(settings, bar)) return;
            }
            if (!key && !tile && !frame && !covered) {
                radii = Corners.pixels(settings, bar == null ? "body" : bar,
                        view.getResources().getDisplayMetrics().density,
                        board && Corners.merge(settings, "top"), board && !floating && Corners.merge(settings, "bottom"));
                previous = view.getOutlineProvider();
                clipped = view.getClipToOutline();
                view.setOutlineProvider(rounded);
                view.setClipToOutline(true);
                view.invalidateOutline();
            }
            if (solid) {
                boardTint = new BoardTint();
                boardTint.attach(view, source, base, settings.getInt("tint"), radii,
                        cut ? top : 0, cut ? bottom : 0);
            } else if (bar == null && !frame && source != null) {
                // Honeyboard colors each existing layer before drawing. LayerDrawable.mutate()
                // recreates those children from shared state, losing the per-key palette.
                alpha = source.getAlpha();
                appliedAlpha = covered ? 0 : alpha * settings.getInt(key || tile ? "keys" : "tint") / 255;
                if (alpha != appliedAlpha) source.setAlpha(appliedAlpha);
            }
            if (bar != null) {
                // The host may supply a completely transparent ColorDrawable.
                // A separate fill has an absolute alpha independent of the native blur.
                barTint = new android.graphics.drawable.GradientDrawable();
                int tint = (base & 0xffffff) | (settings.getInt(settings.getBoolean("joined") ? "tint" : bar + "Tint") << 24);
                barTint.setColor(tint);
                barTint.setCornerRadii(radii);
                barTint.setBounds(0, 0, width, height);
                if (navigation) view.getOverlay().add(barTint);
                else view.setBackground(barTint);
                // One UI attaches its window blur to the background. Replacing it after
                // semSetBlurInfo would silently discard the live blur on the top row.
                blur.apply(view, settings.getInt(settings.getBoolean("joined") ? "blur" : bar + "Blur"), radii, navigation ? 0 : tint);
            }
            if (board && !covered) {
                theme = base;
                int count = 0;
                for (Surface s : surfaces.values()) if (s.key) count++;
                View target = view;
                ViewGroup parent = null;
                for (Surface s : surfaces.values()) {
                    if (s.frame && s.expressionFrame == expression && s.root == root && s.view instanceof android.widget.FrameLayout frameRoot) {
                        parent = frameRoot;
                        break;
                    }
                }
                if ((cut || expression) && parent != null && settings.getInt("blur") > 0) {
                    // Samsung computes its blur region from the view size, ignoring clipBounds.
                    blurParent = parent;
                    blurRegion = new View(view.getContext());
                    blurRegion.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    blurRegion.setBackgroundColor(android.graphics.Color.TRANSPARENT);
                    android.widget.FrameLayout.LayoutParams params =
                            new android.widget.FrameLayout.LayoutParams(width, height - top - bottom);
                    params.topMargin = top;
                    parent.addView(blurRegion, 0, params);
                    blurRegion.layout(0, top, width, height - bottom);
                    target = blurRegion;
                }
                report.accept(blur.apply(target, settings.getInt("blur"), radii) + " · " + count + " 个按键");
            }
            if ((key || tile) && settings.getBoolean("stroke")) {
                edge = new GlassEdge(view, shape, base);
                edge.setAlpha(Math.round(settings.getInt("edgeStrength", 50) * 2.55f));
                view.getOverlay().add(edge);
            }
        }

        void restore() {
            if (underlay != null) {
                underlay.conceal(view, false);
                return;
            }
            if (panel != null) {
                panel.restore();
                return;
            }
            if (candidate != null) {
                candidate.restore();
                return;
            }
            if (edge != null) view.getOverlay().remove(edge);
            edge = null;
            if (boardTint != null) {
                boardTint.detach(view);
                boardTint = null;
            } else if (bar == null && !frame && source != null && alpha != appliedAlpha
                    && source.getAlpha() == appliedAlpha) source.setAlpha(alpha);
            if (view.getOutlineProvider() == rounded) {
                view.setOutlineProvider(previous);
                view.setClipToOutline(clipped);
            }
            if (cut) {
                view.setClipBounds(previousClip);
                cut = false;
            }
            blur.clear(blurRegion == null ? view : blurRegion);
            if (blurRegion != null) {
                blurParent.removeView(blurRegion);
                blurRegion = null;
                blurParent = null;
            }
            if (barApplied) {
                barApplied = false;
                if (!handle && barTint != null && "bottom".equals(bar)) view.getOverlay().remove(barTint);
                if (view.getBackground() == null || view.getBackground() == barTint) view.setBackground(originalBackground);
                originalBackground = null;
                barTint = null;
            }
        }
    }
}
