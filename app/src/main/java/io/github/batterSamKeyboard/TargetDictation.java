package io.github.batterSamKeyboard;

import android.app.Dialog;
import android.content.res.Resources;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import java.util.ArrayList;
import java.util.List;

final class TargetDictation {
    private static final int MAX_ATTEMPTS = 12;
    private static final long RETRY_MS = 150;

    private TargetDictation() {}

    static void arm(InputMethodService ime) {
        String editor = PreviewEditor.key(ime.getCurrentInputEditorInfo());
        if (editor != null) {
            request(ime, DictationProvider.ARM, editor);
        }
    }

    static void cancel(InputMethodService ime) {
        request(ime, DictationProvider.CANCEL, null);
    }

    static void startWhenReady(InputMethodService ime, String selector, EditorInfo editor) {
        if (PreviewEditor.key(editor) == null) return;
        Dialog window = ime.getWindow();
        if (window != null && window.getWindow() != null) {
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
        List<View> matches = new ArrayList<>(2);
        if (ime.isInputViewShown()) findMics(root, selector, matches);
        if (matches.size() > 1) return; // An ambiguous button must never be auto-clicked.
        if (matches.size() == 1) {
            if (request(ime, DictationProvider.CONSUME, PreviewEditor.key(current))) {
                try {
                    matches.get(0).performClick();
                } catch (RuntimeException unavailable) {
                    // Keep manual dictation available if the target rejects the click.
                }
            }
        } else if (attempts > 1) {
            root.postDelayed(() -> tryClick(ime, root, selector, editor, attempts - 1), RETRY_MS);
        }
    }

    private static void findMics(View view, String selector, List<View> matches) {
        if (!view.isShown() || matches.size() >= 2) return;
        if (view.isEnabled() && view.isClickable()
                && BridgeConfig.matches(selector, resourceName(view), view.getContentDescription())) {
            matches.add(view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int position = 0; position < group.getChildCount() && matches.size() < 2; position++) {
                findMics(group.getChildAt(position), selector, matches);
            }
        }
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

    private static boolean request(InputMethodService ime, String method, String editor) {
        try {
            Bundle result = ime.getContentResolver().call(DictationProvider.URI, method, editor, null);
            return result != null && result.getBoolean(DictationProvider.OK);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
