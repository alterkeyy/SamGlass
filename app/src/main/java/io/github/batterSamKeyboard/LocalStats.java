package io.github.batterSamKeyboard;

import android.content.Context;
import android.os.Bundle;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class LocalStats {
    static void describe(Context c, Bundle out) {
        File file = new File(c.getFilesDir(), "dict/sgim_gd_usr.bin");
        if (!file.isFile()) {
            out.putString("learned", "当前键盘未提供中文学习文件");
            return;
        }
        String kind = "搜狗个人学习文件";
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] header = new byte[16];
            if (input.read(header) == 16 && new String(header, StandardCharsets.US_ASCII).startsWith("SQLite format 3")) {
                kind = "SQLite 个人学习库";
            }
        } catch (IOException e) {
            out.putString("learned", "学习文件暂时不可读");
            return;
        }
        out.putString("learned", kind + "  ·  " + android.text.format.Formatter.formatShortFileSize(c, file.length())
                + "\n更新于 " + android.text.format.DateFormat.format("yyyy-MM-dd HH:mm", file.lastModified()));
    }
}
