package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

final class DictionaryStore {
    private final Context context;
    private final SharedPreferences prefs;

    DictionaryStore(Context c) {
        context = c.getApplicationContext();
        prefs = ModuleConfig.prefs(context);
    }

    void save(SharedPreferences.Editor change) {
        change.putLong("revision", System.currentTimeMillis()).putString("dictStatus", "等待三星键盘同步").apply();
        ModuleConfig.changed(context);
    }

    static String name(String display) throws IOException {
        if (display == null || !display.toLowerCase(Locale.ROOT).endsWith(".scel")) throw new IOException("请选择 .scel 词库");
        String name = display.substring(0, display.length() - 5).trim().replace(';', '；');
        if (name.isEmpty() || name.length() > 96) throw new IOException("词库名称应为 1 至 96 个字符");
        return name;
    }

    File copy(Uri uri) throws IOException {
        File temp = File.createTempFile("import", ".tmp", context.getFilesDir());
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(temp)) {
            if (in == null) throw new IOException("无法打开文件");
            byte[] buf = new byte[16384];
            int n, size = 0;
            while ((n = in.read(buf)) != -1) {
                size += n;
                if (size > 64 * 1024 * 1024) throw new IOException("单个词库不能超过 64 MB");
                out.write(buf, 0, n);
            }
            if (size <= 0x2628) throw new IOException("词库文件不完整");
            try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(temp, "r")) {
                if (f.readInt() != 0x40150000 || (f.readByte() & 0xfe) != 0x44) throw new IOException("不是标准搜狗细胞词库");
            }
            return temp;
        } catch (IOException | RuntimeException e) {
            temp.delete();
            throw e;
        }
    }

    String readName(Uri uri) throws IOException {
        try (Cursor cursor = context.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) throw new IOException("无法读取文件名");
            return name(cursor.getString(0));
        }
    }

    void add(File temp, String name) throws JSONException, IOException {
        JSONArray items = new JSONArray(prefs.getString("items", "[]"));
        JSONObject system = new JSONObject(prefs.getString("system", "{}"));
        int id = prefs.getInt("next", 90001);
        while (id <= 99999 && (system.has(String.valueOf(id)) || file(id).exists())) id++;
        if (id > 99999) throw new IOException("词库编号已用尽");
        items.put(new JSONObject().put("name", name).put("id", id).put("enabled", true));
        if (!temp.renameTo(file(id))) throw new IOException("词库保存失败");
        save(prefs.edit().putString("items", items.toString()).putInt("next", id + 1));
    }

    File file(int id) { return new File(context.getFilesDir(), id + ".scel"); }
}
