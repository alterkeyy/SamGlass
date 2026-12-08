package io.github.voicebridge;

import android.app.Dialog;
import android.content.res.Resources;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

final class TargetDictation {
    private static final int MAX_ATTEMPTS = 12;
    private static final long RETRY_MS = 150;

    private TargetDictation() {}

    static void arm(InputMethodService ime) {
        request(ime, DictationProvider.ARM, ime.getCurrentInputEditorInfo());
    }

    static void startWhenReady(InputMethodService ime, String selector, EditorInfo editor) {
        Dialog window = ime.getWindow();
        if (window != null && window.getWindow() != null && editor != null) {
            View root = window.getWindow().getDecorView();
            root.post(() -> tryClick(ime, root, selector, editor, MAX_ATTEMPTS));
        }
    }

    private static void tryClick(InputMethodService ime, View root, String selector,
                                 EditorInfo editor, int attempts) {
        EditorInfo current = ime.getCurrentInputEditorInfo();
        if (current == null || current != editor || !root.isAttachedToWindow()) {
            return;
        }
        View mic = ime.isInputViewShown() ? findMic(root, selector) : null;
        if (mic != null) {
            if (request(ime, DictationProvider.CONSUME, current)) {
                mic.performClick();
            }
        } else if (attempts > 1) {
            root.postDelayed(() -> tryClick(ime, root, selector, editor, attempts - 1), RETRY_MS);
        }
    }

    private static View findMic(View view, String selector) {
        if (!view.isShown()) {
            return null;
        }
        if (view.isEnabled() && view.isClickable()
                && BridgeConfig.matches(selector, resourceName(view), view.getContentDescription())) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int position = 0; position < group.getChildCount(); position++) {
                View mic = findMic(group.getChildAt(position), selector);
                if (mic != null) {
                    return mic;
                }
            }
        }
        return null;
    }

    static String resourceName(View view) {
        if (view.getId() != View.NO_ID) {
            try {
                return view.getResources().getResourceName(view.getId());
            } catch (Resources.NotFoundException ignored) {
                // A view can have a programmatically generated ID.
            }
        }
        return "";
    }

    private static boolean request(InputMethodService ime, String method, EditorInfo editor) {
        if (editor == null) {
            return false;
        }
        try {
            Bundle result = ime.getContentResolver().call(DictationProvider.URI, method, editor.packageName, null);
            return result != null && result.getBoolean(DictationProvider.OK);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
