package io.github.batterSamKeyboard;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;

import androidx.core.widget.NestedScrollView;

/** Let the compositor sample live page content beneath the IME, including during a fling. */
final class ImeScrollView extends NestedScrollView {
    ImeScrollView(Context context) {
        super(context);
        setClipToPadding(false);
        setFillViewport(true);
    }

    void setImeInset(int bottom) {
        if (bottom == getPaddingBottom()) return;
        setPadding(0, 0, 0, bottom);
        if (bottom > 0 && isShown()) post(this::revealEditor);
    }

    private void revealEditor() {
        View editor = findFocus();
        if (editor == null || !editor.onCheckIsTextEditor() || !editor.isShown()) return;
        Rect bounds = new Rect();
        editor.getDrawingRect(bounds);
        offsetDescendantRectToMyCoords(editor, bounds);
        int delta = computeScrollDeltaToGetChildRectOnScreen(bounds);
        if (delta != 0) scrollBy(0, delta);
    }

    @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        if (getPaddingBottom() == 0) return super.computeScrollDeltaToGetChildRectOnScreen(rect);
        int top = getScrollY();
        int end = top + getHeight() - getPaddingBottom();
        int margin = Math.round(12 * getResources().getDisplayMetrics().density);
        if (rect.bottom > end - margin) return Math.min(rect.top - top, rect.bottom - end + margin);
        if (rect.top < top + margin) return rect.top - top - margin;
        return 0;
    }
}
