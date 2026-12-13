package io.github.batterSamKeyboard;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** Bounded SCEL preview. Dictionary weights are unrelated to personal keystroke counts. */
final class WordList {
    private static final int LIMIT = 100;
    private static final class Entry {
        final String word;
        final int weight;

        Entry(String word, int weight) {
            this.word = word;
            this.weight = weight;
        }
    }

    private static int read16(DataInputStream stream) throws IOException {
        int low = stream.readUnsignedByte();
        return low | stream.readUnsignedByte() << 8;
    }

    private static void skip(DataInputStream stream, int count) throws IOException {
        if (stream.skipBytes(count) != count) throw new IOException("文件不完整");
    }

    static String inspect(File file) throws IOException {
        if (!file.isFile() || file.length() > 64 * 1024 * 1024) throw new IOException("文件不可用");
        Comparator<Entry> order = Comparator.comparingInt((Entry entry) -> entry.weight)
                .thenComparing(entry -> entry.word, Comparator.reverseOrder());
        PriorityQueue<Entry> best = new PriorityQueue<>(order);
        Map<Integer, Integer> characters = new HashMap<>();
        int count = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            if (in.readInt() != 0x40150000) throw new IOException("不支持此词库格式");
            int type = in.readUnsignedByte();
            if (type != 0x44 && type != 0x45) throw new IOException("不支持此词库版本");
            skip(in, (type == 0x44 ? 0x2628 : 0x26c4) - 5);
            while (in.available() > 0) {
                int size = read16(in);
                if (size == 0) break;
                int phoneticBytes = read16(in);
                if (phoneticBytes > 2048 || (phoneticBytes & 1) != 0) throw new IOException("拼音表异常");
                skip(in, phoneticBytes);
                for (int i = 0; i < size; i++) {
                    int bytes = read16(in);
                    if (bytes < 2 || bytes > 512 || (bytes & 1) != 0) throw new IOException("词条长度异常");
                    byte[] buf = new byte[bytes];
                    in.readFully(buf);
                    String word = new String(buf, StandardCharsets.UTF_16LE);
                    int ext = read16(in);
                    if (ext < 2) throw new IOException("词条缺少权重");
                    int weight = read16(in);
                    skip(in, ext - 2);
                    best.add(new Entry(word, weight));
                    if (best.size() > LIMIT) best.remove();
                    word.codePoints().filter(cp -> Character.isIdeographic(cp))
                            .forEach(cp -> characters.merge(cp, 1, Integer::sum));
                    count++;
                }
            }
        }
        StringBuilder text = new StringBuilder("共 " + count + " 个词条。以下数据来自词库，不代表个人输入次数。");
        text.append("\n\n常见汉字  ·  词条中的出现次数\n");
        characters.entrySet().stream().sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed()
                .thenComparingInt(Map.Entry::getKey)).limit(30)
                .forEach(e -> text.appendCodePoint(e.getKey()).append(" ").append(e.getValue()).append("    "));
        text.append("\n\n词条  ·  词库权重前 ").append(best.size()).append(" 项\n");
        best.stream().sorted(order.reversed()).forEach(e ->
                text.append(e.word).append("    ").append(e.weight).append('\n'));
        return text.toString();
    }
}
