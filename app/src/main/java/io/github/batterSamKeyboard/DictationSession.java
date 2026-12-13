package io.github.batterSamKeyboard;

/** One explicitly requested keyboard transition, valid briefly and usable once. */
final class DictationSession {
    static final long LIFETIME_MS = 4_000;
    private String ime = "";
    private String editor = "";
    private long expiresAt;

    synchronized void arm(String ime, String editor, long now) {
        this.ime = ime;
        this.editor = editor;
        expiresAt = now + LIFETIME_MS;
    }

    synchronized void clear() {
        ime = "";
        editor = "";
        expiresAt = 0;
    }

    synchronized boolean consume(String activeIme, String currentEditor, long now) {
        if (expiresAt <= now || !ime.equals(activeIme) || !editor.equals(currentEditor)) {
            return false;
        }
        clear();
        return true;
    }
}
