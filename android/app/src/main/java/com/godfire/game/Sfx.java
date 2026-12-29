package com.godfire.game;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/** Suara dibuat saat aplikasi dibuka, tanpa file aset. */
final class Sfx implements Game.Fx {
    private static final int HZ = 22050;
    private final SoundPool pool = new SoundPool.Builder().setMaxStreams(8)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build();
    private final int[] ids = new int[5];
    float volume = .7f;

    Sfx(Context c) {
        // 0 tembakan ringan, 1 berat, 2 kena, 3 klik, 4 terluka
        float[][] spec = {{.12f, 0, .55f}, {.3f, 0, .18f}, {.07f, 1100, 0}, {.06f, 320, 0}, {.15f, 110, 0}};
        for (int i = 0; i < spec.length; i++) {
            try {
                File f = new File(c.getCacheDir(), "s" + i + ".wav");
                write(f, spec[i][0], spec[i][1], spec[i][2]);
                ids[i] = pool.load(f.getPath(), 1);
            } catch (Exception ignored) { }
        }
    }
    private static void write(File f, float seconds, float freq, float lowpass) throws Exception {
        int n = (int) (HZ * seconds);
        ByteBuffer b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(HZ).putInt(HZ * 2).putShort((short) 2).putShort((short) 16)
                .put("data".getBytes()).putInt(n * 2);
        Random r = new Random(1);
        float last = 0;
        for (int i = 0; i < n; i++) {
            float env = (float) Math.exp(-5f * i / n), v;
            if (freq > 0) v = (float) Math.sin(2 * Math.PI * freq * i / HZ) * .6f;
            else v = last += (r.nextFloat() * 2 - 1 - last) * lowpass;
            b.putShort((short) (v * env * 30000));
        }
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(b.array()); }
    }
    @Override public void sound(int kind, float v) { float x = v * volume; if (x > .01f) pool.play(ids[kind], x, x, 1, 0, 1); }
    void release() { pool.release(); }
}
