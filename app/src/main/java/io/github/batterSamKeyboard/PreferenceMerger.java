package io.github.batterSamKeyboard;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure string manipulation for Samsung Keyboard cell-dict preferences.
 * No Android dependencies — testable without instrumentation.
 */
public final class PreferenceMerger {

    /** Parsed entry from pre_cell_enabled format: "名称(ID)" */
    public static final class EnabledEntry {
        public final int id;
        public final String name;

        public EnabledEntry(int id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    /**
     * Parse pre_cell_installed format: "12345;67890;"
     * Returns insertion-order-preserving set of ID strings.
     */
    public static LinkedHashSet<String> parseInstalled(String installedStr) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (installedStr == null || installedStr.isEmpty()) {
            return result;
        }
        for (String s : installedStr.split(";")) {
            s = s.trim();
            if (!s.isEmpty()) {
                result.add(s);
            }
        }
        return result;
    }

    /**
     * Parse pre_cell_enabled format: "名称1(12345);名称2(67890);"
     * Entries without "(ID)" suffix are skipped.
     */
    public static List<EnabledEntry> parseEnabled(String enabledStr) {
        List<EnabledEntry> result = new ArrayList<>();
        if (enabledStr == null || enabledStr.isEmpty()) {
            return result;
        }
        for (String s : enabledStr.split(";")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            int startIdx = s.lastIndexOf('(');
            int endIdx = s.lastIndexOf(')');
            if (startIdx != -1 && endIdx != -1 && endIdx > startIdx) {
                String idStr = s.substring(startIdx + 1, endIdx);
                try {
                    int id = Integer.parseInt(idStr);
                    String name = s.substring(0, startIdx);
                    result.add(new EnabledEntry(id, name));
                } catch (NumberFormatException ignored) {
                    // malformed entry — skip
                }
            }
        }
        return result;
    }

    /** Format a set of ID strings back to "12345;67890;" */
    public static String formatInstalled(Set<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            sb.append(id).append(";");
        }
        return sb.toString();
    }

    /** Format enabled entries back to "名称1(12345);名称2(67890);" */
    public static String formatEnabled(List<EnabledEntry> entries) {
        StringBuilder sb = new StringBuilder();
        for (EnabledEntry entry : entries) {
            sb.append(entry.name).append("(").append(entry.id).append(");");
        }
        return sb.toString();
    }

    // Adapted from BetterHoneyboard. Only remove IDs actually claimed by this module.
    static String mergeInstalled(String original, Set<String> owned, Set<String> active) {
        Set<String> ids = parseInstalled(original);
        ids.removeAll(owned);
        ids.addAll(active);
        return formatInstalled(ids);
    }

    static String mergeEnabled(String original, Set<String> owned, Map<String, String> active) {
        StringBuilder out = new StringBuilder();
        for (String token : original.split(";")) {
            if (token.isEmpty()) continue;
            int i = token.lastIndexOf('(');
            if (i >= 0 && token.endsWith(")") && owned.contains(token.substring(i + 1, token.length() - 1))) continue;
            out.append(token).append(';');
        }
        active.forEach((id, name) -> out.append(name).append('(').append(id).append(");"));
        return out.toString();
    }

    private PreferenceMerger() {}
}
