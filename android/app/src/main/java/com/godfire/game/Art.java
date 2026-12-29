package com.godfire.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** Semua gambar game tersimpan terkunci di assets/godfire.dat dan dibuka lewat C++. */
final class Art {
    static { System.loadLibrary("godfire"); }
    private static native byte[] nOpen(byte[] locked);
    private static final Map<String, byte[]> files = new HashMap<>();

    /** false kalau berkas gambar rusak atau sudah diubah. */
    static synchronized boolean load(Context c) {
        if (!files.isEmpty()) return true;
        try (InputStream in = c.getAssets().open("godfire.dat")) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[65536];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            byte[] plain = nOpen(all.toByteArray());
            if (plain == null) return false;
            ByteBuffer b = ByteBuffer.wrap(plain);
            for (int count = b.getInt(); count > 0; count--) {
                byte[] name = new byte[b.get() & 255];
                b.get(name);
                byte[] data = new byte[b.getInt()];
                b.get(data);
                files.put(new String(name, "UTF-8"), data);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    static synchronized Bitmap get(String name) {
        byte[] data = files.get(name);
        if (data == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        return BitmapFactory.decodeByteArray(data, 0, data.length, o);
    }
}
