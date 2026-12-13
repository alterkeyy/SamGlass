package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** BetterHoneyboard's SyncWorker and DictCompiler adapted for the Samsung IME process. */
final class CellSync {
    private static final String INSTALLED = "pre_cell_installed";
    private static final String ENABLED = "pre_cell_enabled";
    private static final String OWNED = "samglass_owned";

    private static final String INCLUDED = "samglass_included";
    private static final String MUTED = "samglass_muted";

    static Bundle sync(Context c, Bundle config) {
        Bundle result = new Bundle();
        List<File> added = new ArrayList<>();
        try {
            File dir = new File(c.getDataDir(), "app_sogoudb/celldict");
            SharedPreferences p = c.getSharedPreferences(c.getPackageName() + "_preferences", Context.MODE_PRIVATE);
            String before = p.getString(INSTALLED, "");
            String names = p.getString(ENABLED, "");
            Set<String> owned = p.getStringSet(OWNED, java.util.Collections.emptySet());
            Set<String> previousIncluded = p.getStringSet(INCLUDED, java.util.Collections.emptySet());
            Set<String> included = new TreeSet<>(config.getStringArrayList("included"));
            if (!config.getBoolean("dictionary")) included.clear();
            String muted = p.getString(MUTED, "");
            Map<String, String> active = new LinkedHashMap<>();
            JSONArray items = new JSONArray(config.getString("items", "[]"));
            for (int i = 0; config.getBoolean("dictionary") && i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                String id = item.getString("id");
                if (!id.matches("9[0-9]{4}")) throw new IOException("编号无效");
                if (item.getBoolean("enabled")) active.put(id, item.getString("name"));
            }
            Map<String, String> system = new LinkedHashMap<>();
            for (PreferenceMerger.EnabledEntry e : PreferenceMerger.parseEnabled(names)) {
                if (!owned.contains(String.valueOf(e.id)) && !previousIncluded.contains(String.valueOf(e.id))) system.put(String.valueOf(e.id), e.name);
            }
            Set<String> overrides = new TreeSet<>();
            for (PreferenceMerger.EnabledEntry e : PreferenceMerger.parseEnabled(muted)) {
                String id = String.valueOf(e.id);
                overrides.add(id);
                system.putIfAbsent(id, e.name);
            }
            JSONObject original = new JSONObject(system);
            result.putString("original", original.toString());
            File[] files = dir.listFiles();
            if (files != null) for (File file : files) {
                String id = file.getName().replaceFirst("[.]scel$", "");
                if (file.getName().endsWith(".scel") && id.matches("[0-9]+") && !owned.contains(id)) {
                    system.putIfAbsent(id, id);
                }
            }
            StringBuilder missing = new StringBuilder(";");
            for (String id : system.keySet()) {
                if (!new File(dir, id + ".scel").isFile()) missing.append(id).append(';');
            }
            StringBuilder empty = new StringBuilder(";");
            for (String id : system.keySet()) {
                if (new File(dir, id + ".scel").length() == 0x2628) empty.append(id).append(';');
            }
            result.putString("empty", empty.toString());
            result.putString("missing", missing.toString());
            result.putString("system", new JSONObject(system).toString());
            Set<String> excluded = new TreeSet<>(config.getStringArrayList("excluded"));
            if (!config.getBoolean("dictionary")) excluded.clear();
            StringBuilder nextMuted = new StringBuilder();
            Map<String, String> restored = new LinkedHashMap<>();
            for (String id : system.keySet()) {
                if (!original.has(id)) continue;
                if (config.getBoolean("dictionary") && excluded.contains(id)) {
                    overrides.add(id);
                    nextMuted.append(system.get(id)).append('(').append(id).append(");");
                } else if (overrides.contains(id)) {
                    restored.put(id, system.get(id));
                }
            }
            included.retainAll(system.keySet());
            overrides.addAll(previousIncluded);
            for (String id : included) {
                if (!original.has(id)) restored.put(id, system.get(id));
            }
            boolean untouched = owned.isEmpty() && active.isEmpty() && overrides.isEmpty() && included.isEmpty();
            boolean usable = false;
            for (String id : system.keySet()) {
                if (original.has(id) && new File(dir, id + ".scel").length() > 0x2628) usable = true;
            }
            if (untouched && (!config.getBoolean("dictionary") || !usable)) {
                result.putString("dictStatus", config.getBoolean("dictionary")
                        ? "请选择本地词库或导入 .scel 文件" : "词库调整已关闭");
                result.putBoolean("ok", true);
                return result;
            }
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("词库目录不可用");
            for (String id : active.keySet()) {
                File destination = new File(dir, id + ".scel");
                if (!owned.contains(id) && (destination.exists() || system.containsKey(id)
                        || PreferenceMerger.parseInstalled(before).contains(id))) throw new IOException("编号冲突 " + id);
                if (destination.isFile()) continue;
                Uri uri = Uri.withAppendedPath(DictationProvider.URI, destination.getName());
                File temp = File.createTempFile("samglass", ".tmp", dir);
                try (InputStream input = c.getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IOException("无法读取词库");
                    Files.copy(input, temp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temp.toPath(), destination.toPath());
                    added.add(destination);
                } finally {
                    temp.delete();
                }
            }
            Set<String> registered = new TreeSet<>(active.keySet());
            registered.addAll(included);
            Set<String> managed = new TreeSet<>(owned);
            managed.addAll(previousIncluded);
            String installed = PreferenceMerger.mergeInstalled(before, managed, registered);
            overrides.addAll(owned);
            restored.putAll(active);
            String enabled = PreferenceMerger.mergeEnabled(names, overrides, restored);
            if (enabled.isEmpty() && names.isEmpty() && active.isEmpty()) {
                throw new IOException("尚无可编译的词库");
            }
            if (!p.edit().putString(INSTALLED, installed).putString(ENABLED, enabled)
                    .putStringSet(INCLUDED, included).putString(MUTED, nextMuted.toString()).putStringSet(OWNED, new TreeSet<>(active.keySet())).commit()) {
                restore(p, before, names, owned, muted, previousIncluded);
                throw new IOException("无法更新词库设置");
            }
            try {
                int count = compile(c, dir, enabled, installed, excluded, !previousIncluded.isEmpty() || !owned.isEmpty()
                        || !excluded.isEmpty());
                result.putString("dictStatus", "已编译 " + count + " 个词库"
                        + (missing.length() > 1 || empty.length() > 1 ? " · 已跳过空文件和缺失文件" : ""));
            } catch (Exception | LinkageError e) {
                restore(p, before, names, owned, muted, previousIncluded);
                throw e;
            }
            added.clear();
            for (String id : owned) {
                if (!active.containsKey(id) && id.matches("9[0-9]{4}")) new File(dir, id + ".scel").delete();
            }
            result.putBoolean("ok", true);
        } catch (Exception | LinkageError e) {
            for (File file : added) file.delete();
            Log.w("SamGlass", "Cell dictionary sync failed", e);
            result.putString("dictStatus", "同步失败 · " + (e instanceof IOException ? e.getMessage() : e.getClass().getSimpleName()));
        }
        return result;
    }

    private static void restore(SharedPreferences p, String installed, String enabled, Set<String> owned, String muted, Set<String> included) {
        p.edit().putString(INSTALLED, installed).putString(ENABLED, enabled).putStringSet(OWNED, owned).putStringSet(INCLUDED, included).putString(MUTED, muted).commit();
    }

    private static int compile(Context c, File dir, String enabled, String installed, Set<String> excluded, boolean removing) throws Exception {
        List<byte[]> paths = new ArrayList<>();
        Set<String> ids = PreferenceMerger.parseInstalled(installed);
        for (PreferenceMerger.EnabledEntry entry : PreferenceMerger.parseEnabled(enabled)) {
            ids.add(String.valueOf(entry.id));
        }
        ids.removeAll(excluded);
        for (String id : ids) {
            if (!id.matches("[0-9]+")) continue;
            File file = new File(dir, id + ".scel");
            if (!file.isFile()) continue;
            if (file.length() == 0x2628) continue;
            paths.add(file.getAbsolutePath().getBytes(StandardCharsets.UTF_8));
        }
        if (paths.isEmpty() && !enabled.isEmpty() && !removing) throw new IOException("没有有效词条，请导入非空词库");
        ClassLoader loader = c instanceof android.inputmethodservice.InputMethodService
                ? c.getClass().getClassLoader() : c.getClassLoader();
        Class<?> type = Class.forName("com.sohu.inputmethod.engine.IMEInterface", true, loader);
        if (c instanceof android.inputmethodservice.InputMethodService) {
            Class<?> base = Class.forName("com.sohu.inputmethod.sdk.base.BaseInterfaceImpl", true, loader);
            if (base.getField("sBaseInterfaceImplContext").get(null) == null) {
                Object instance = base.getMethod("getInstance", Context.class).invoke(null, c);
                base.getMethod("initBaseCoreInterface").invoke(instance);
            }
        }
        Object engine = type.getMethod("getInstance", Context.class).invoke(null, c);
        Object code = paths.isEmpty() ? type.getMethod("clearCellDict").invoke(engine)
                : type.getMethod("buildCellDict", byte[][].class, int.class, byte[].class, boolean.class)
                    .invoke(engine, paths.toArray(new byte[0][]), paths.size(), new byte[4096], false);
        if (Integer.valueOf(-1).equals(code)) throw new IOException("搜狗引擎拒绝编译");
        return paths.size();
    }
}
