package io.github.batterSamKeyboard;

import org.junit.Test;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class WordListTest {
    @Test public void ranksWordsAndCharactersSeparatelyAndRejectsTruncation() throws Exception {
        File file = File.createTempFile("fixture", ".scel");
        try {
            ByteBuffer data = ByteBuffer.allocate(11000).order(ByteOrder.LITTLE_ENDIAN);
            data.putInt(0x1540).put((byte) 0x44);
            data.position(0x2628);
            data.putShort((short) 2).putShort((short) 2).putShort((short) 1);
            for (String word : new String[]{"星光", "星璃"}) {
                data.putShort((short) 4).put(word.getBytes(StandardCharsets.UTF_16LE));
                data.putShort((short) 2).putShort((short) (word.equals("星璃") ? 77 : 12));
            }
            Files.write(file.toPath(), java.util.Arrays.copyOf(data.array(), data.position()));
            String preview = WordList.inspect(file);
            assertTrue(preview.contains("星 2"));
            assertTrue(preview.indexOf("星璃") < preview.indexOf("星光"));
            Files.write(file.toPath(), java.util.Arrays.copyOf(data.array(), data.position() - 1));
            assertThrows(IOException.class, () -> WordList.inspect(file));
        } finally {
            file.delete();
        }
    }
}
