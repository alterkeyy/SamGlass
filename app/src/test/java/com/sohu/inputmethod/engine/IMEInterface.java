package com.sohu.inputmethod.engine;

import android.content.Context;

/** JVM stand-in for the native API. Never packaged in the module. */
public final class IMEInterface {
    public static int result;
    public static int count;

    public static IMEInterface getInstance(Context context) { return new IMEInterface(); }

    public int buildCellDict(byte[][] paths, int size, byte[] buffer, boolean append) {
        count = size;
        return result;
    }

    public int clearCellDict() {
        count = 0;
        return result;
    }
}
