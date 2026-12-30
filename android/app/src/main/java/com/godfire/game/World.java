package com.godfire.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Peta, tabrakan, dan raycast. Seed yang sama menghasilkan peta yang sama di semua HP. */
public final class World {
    public static final class Box {
        public final float x0, x1, y0, y1, z0, z1; public final int color;
        Box(float x, float z, float w, float d, float h, int color, float y) {
            x0 = x - w / 2; x1 = x + w / 2; y0 = y; y1 = y + h; z0 = z - d / 2; z1 = z + d / 2; this.color = color;
        }
    }
    public final float size;
    public final List<Box> boxes = new ArrayList<>();
    private final List<float[]> spots = new ArrayList<>();
    /** Titik tengah tiap rumah. */
    public final List<float[]> houses = new ArrayList<>();
    public static final int ROOF = 0x9e3b2f, FLOOR = 0x8a6a45, GLOO = 0x010203;
    /** Dinding gloo: sementara, bisa dipasang dan hilang saat pertandingan. */
    public Box wall(float x, float z, boolean alongX) {
        Box b = new Box(x, z, alongX ? 3 : .5f, alongX ? .5f : 3, 2.1f, GLOO, 0);
        boxes.add(b); flat = null;
        return b;
    }
    public float gravity = 20;
    /** Arah permukaan tembok di titik itu {nx, nz}; null kalau bukan dinding tegak. */
    public float[] wallNormal(float x, float y, float z) {
        for (Box b : boxes) {
            if (x < b.x0 - .03f || x > b.x1 + .03f || z < b.z0 - .03f || z > b.z1 + .03f || y < b.y0 || y > b.y1 || b.color == GLOO) continue;
            if (Math.abs(x - b.x0) < .03f) return new float[]{-1, 0};
            if (Math.abs(x - b.x1) < .03f) return new float[]{1, 0};
            if (Math.abs(z - b.z0) < .03f) return new float[]{0, -1};
            if (Math.abs(z - b.z1) < .03f) return new float[]{0, 1};
        }
        return null;
    }
    public void remove(Box b) { boxes.remove(b); flat = null; }
    private static final float R = .42f, H = 1.8f;

    public World(long seed, float size) {
        this.size = size;
        Random r = new Random(seed);
        for (int s = -1; s <= 1; s += 2) { add(s * (size + 1), 0, 2, size * 2 + 4, 6, 0x4a5568); add(0, s * (size + 1), size * 2 + 4, 2, 6, 0x4a5568); }
        boolean big = size > 60;
        int[] paint = {0xb5651d, 0x8d99ae, 0xa8763e, 0x6d597a};
        if (big) {
            for (int i = 0, n = 26; i < 400 && houses.size() < n; i++) {
                float[] p = spot(r, 8f);
                if (p == null) continue;
                if (houses.size() % 2 == 0) tower(p[0], p[1], paint[r.nextInt(4)], r.nextBoolean() ? 1 : -1);
                else house(p[0], p[1], paint[r.nextInt(4)]);
            }
        } else {
            // 4 vs 4: posisi simetris supaya adil
            float[][] at = {{0, 0}, {-19, -20}, {19, 20}, {-19, 20}, {19, -20}};
            for (float[] p : at) {
                spots.add(new float[]{p[0], p[1], 8f});
                int c = paint[r.nextInt(4)];
                // rumah sudut bertingkat, tangganya menghadap ke tengah peta
                if (p[0] != 0) tower(p[0], p[1], c, p[0] > 0 ? -1 : 1);
                else house(p[0], p[1], c);
            }
        }
        for (int i = 0, made = 0, n = big ? 70 : 18; i < n * 8 && made < n; i++) {
            float[] p = spot(r, 2.5f); if (p == null) continue; made++;
            float k = r.nextFloat();
            if (k < .5f) add(p[0], p[1], 2, 2, 1.1f, 0x9c6b30);
            else if (k < .75f) add(p[0], p[1], 4, .8f, 2.4f, 0x718096);
            else add(p[0], p[1], .8f, 4, 2.4f, 0x718096);
        }
        for (int i = 0, made = 0, n = big ? 90 : 10; i < n * 8 && made < n; i++) {
            float[] p = spot(r, 1.5f); if (p == null) continue; made++;
            add(p[0], p[1], .7f, .7f, 2.6f, 0x6b4226);
            boxes.add(new Box(p[0], p[1], 2.6f, 2.6f, 1.8f, 0x2f7d32, 2.6f));
        }
    }
    /** Rumah 10 x 9: dua pintu (depan-belakang), jendela di semua sisi, atap, dan peti di dalam. */
    private void house(float x, float z, int c) {
        houses.add(new float[]{x, z});
        for (int s = -1; s <= 1; s += 2) {
            float wz = z + s * 4.5f, wx = x + s * 5;
            // sisi berpintu: pintu di tengah, satu jendela di kiri dan kanan
            for (int side = -1; side <= 1; side += 2) {
                add(x + side * 1.5f, wz, 1, .4f, 3.4f, c);
                window(x + side * 2.8f, wz, 1.6f, .4f, c);
                add(x + side * 4.3f, wz, 1.4f, .4f, 3.4f, c);
            }
            boxes.add(new Box(x, wz, 2, .4f, 1.0f, c, 2.4f)); // kusen atas pintu
            // sisi samping: satu jendela lebar di tengah
            add(wx, z - 2.75f, .4f, 3.1f, 3.4f, c);
            add(wx, z + 2.75f, .4f, 3.1f, 3.4f, c);
            window(wx, z, .4f, 2.4f, c);
        }
        boxes.add(new Box(x, z, 11, 10, .35f, ROOF, 3.4f));
        boxes.add(new Box(x, z, 10, 9, .03f, FLOOR, 0));
        add(x - 3.6f, z - 2.8f, 1.6f, 1.6f, 1.1f, 0x7a5230);
        add(x + 3.6f, z + 2.8f, 1.6f, 1.6f, 1.1f, 0x7a5230);
    }
    /** Rumah 2 lantai: lantai bawah sama seperti rumah biasa, tangga di sisi {@code side}, lantai atas berjendela. */
    private void tower(float x, float z, int c, int side) {
        house(x, z, c);
        float up = 3.75f, rise = up / 9;
        for (int i = 0; i < 9; i++) add(x + side * 6.4f, z + 4.2f - i * .6f, 1.8f, .6f, rise * (i + 1), FLOOR);
        boxes.add(new Box(x + side * 6.4f, z - 1.8f, 1.8f, 2.4f, .35f, FLOOR, 3.4f)); // bordes
        for (int s = -1; s <= 1; s += 2) {
            float wz = z + s * 4.5f;
            for (int k = -1; k <= 1; k++) add(x + k * 4.3f, wz, 1.4f, .4f, 2.8f, c, up);
            for (int k = -1; k <= 1; k += 2) window(x + k * 2.15f, wz, 2.9f, .4f, c, up);
            float wx = x + s * 5;
            if (s == side) { // pintu dari tangga
                add(wx, z - 3.6f, .4f, 1.8f, 2.8f, c, up);
                add(wx, z + 1.8f, .4f, 5.4f, 1.1f, c, up);
                add(wx, z + 3.75f, .4f, 1.5f, 1.7f, c, up + 1.1f);
                add(wx, z - .1f, .4f, 1.6f, 1.7f, c, up + 1.1f);
                boxes.add(new Box(wx, z - 1.8f, .4f, 1.8f, .4f, c, up + 2.4f));
            } else {
                add(wx, z - 3f, .4f, 2.6f, 2.8f, c, up);
                add(wx, z + 3f, .4f, 2.6f, 2.8f, c, up);
                window(wx, z, .4f, 3.4f, c, up);
            }
        }
        boxes.add(new Box(x, z, 11, 10, .3f, ROOF, up + 2.8f));
        add(x - side * 3.2f, z - 2.6f, 1.6f, 1.6f, 1.1f, 0x7a5230, up);
        add(x - side * 3.2f, z + 2.6f, 1.6f, 1.6f, 1.1f, 0x7a5230, up);
    }
    private void add(float x, float z, float w, float d, float h, int c, float y) { boxes.add(new Box(x, z, w, d, h, c, y)); }
    private void window(float x, float z, float w, float d, int c, float y) {
        add(x, z, w, d, 1.1f, c, y);
        add(x, z, w, d, .55f, c, y + 2.25f);
    }
    private void window(float x, float z, float w, float d, int c) {
        add(x, z, w, d, 1.1f, c);
        boxes.add(new Box(x, z, w, d, 1.15f, c, 2.25f));
    }
    private void add(float x, float z, float w, float d, float h, int c) { boxes.add(new Box(x, z, w, d, h, c, 0)); }
    private float[] spot(Random r, float rad) {
        float x = (r.nextFloat() * 2 - 1) * (size - rad - 1), z = (r.nextFloat() * 2 - 1) * (size - rad - 1);
        for (float[] p : spots) if (Math.hypot(p[0] - x, p[1] - z) <= p[2] + rad) return null;
        spots.add(new float[]{x, z, rad});
        return new float[]{x, z};
    }

    static { System.loadLibrary("godfire"); }
    private float[] flat;
    private static native float nRay(float[] boxes, float ox, float oy, float oz, float dx, float dy, float dz, float max);
    private static native boolean nBlocked(float[] boxes, float x, float y, float z);
    private static native float nGround(float[] boxes, float x, float y, float z);
    private float[] flat() {
        if (flat == null || flat.length != boxes.size() * 6) {
            flat = new float[boxes.size() * 6];
            int i = 0;
            for (Box b : boxes) { flat[i++] = b.x0; flat[i++] = b.x1; flat[i++] = b.y0; flat[i++] = b.y1; flat[i++] = b.z0; flat[i++] = b.z1; }
        }
        return flat;
    }

    public boolean blocked(float x, float y, float z) { return nBlocked(flat(), x, y, z); }
    /** Gerakkan aktor; true kalau tertahan tembok. */
    public boolean move(Actor a, float dx, float dz, float dt) {
        boolean hit = false;
        if (a.noclip) { a.x = Math.max(1 - size, Math.min(size - 1, a.x + dx)); a.z = Math.max(1 - size, Math.min(size - 1, a.z + dz)); }
        else {
            if (!blocked(a.x + dx, a.y, a.z)) a.x += dx; else hit = true;
            if (!blocked(a.x, a.y, a.z + dz)) a.z += dz; else hit = true;
        }
        a.vy -= gravity * dt;
        float ny = a.y + a.vy * dt, g = nGround(flat(), a.x, a.y, a.z);
        a.ground = ny <= g;
        if (a.ground) { ny = g; a.vy = 0; }
        a.y = ny;
        return hit;
    }

    private static float slab(float[] o, float[] d, float x0, float x1, float y0, float y1, float z0, float z1) {
        float t0 = 0, t1 = 1e9f;
        for (int i = 0; i < 3; i++) {
            float lo = i == 0 ? x0 : i == 1 ? y0 : z0, hi = i == 0 ? x1 : i == 1 ? y1 : z1;
            if (Math.abs(d[i]) < 1e-7f) { if (o[i] < lo || o[i] > hi) return 1e9f; continue; }
            float a = (lo - o[i]) / d[i], b = (hi - o[i]) / d[i];
            if (a > b) { float t = a; a = b; b = t; }
            if (a > t0) t0 = a;
            if (b < t1) t1 = b;
            if (t0 > t1) return 1e9f;
        }
        return t0;
    }
    public float rayWall(float[] o, float[] d, float max) { return nRay(flat(), o[0], o[1], o[2], d[0], d[1], d[2], max); }
    /** {jarak, zona Data.LEGS..Data.HEAD} */
    public static float[] rayActor(Actor a, float[] o, float[] d) {
        float neck = a.crouch ? .9f : 1.45f, top = a.crouch ? 1.4f : 2;
        float k = a.scale;
        float body = slab(o, d, a.x - .45f * k, a.x + .45f * k, a.y, a.y + neck * k, a.z - .45f * k, a.z + .45f * k);
        float head = slab(o, d, a.x - .28f * k, a.x + .28f * k, a.y + neck * k, a.y + top * k, a.z - .28f * k, a.z + .28f * k);
        if (head <= body) return new float[]{head, Data.HEAD};
        float h = body < 1e8f ? (o[1] + d[1] * body - a.y) / (neck * k) : 0; // tinggi titik kena, 0..1 sampai leher
        return new float[]{body, h < .5f ? Data.LEGS : h < .76f ? Data.BODY : Data.CHEST};
    }
    public static float eye(Actor a) { return a.crouch ? 1.05f : 1.6f; }
    public boolean sees(Actor a, Actor b) {
        float[] o = {a.x, a.y + eye(a), a.z}, d = {b.x - a.x, b.y + (b.crouch ? .8f : 1.2f) - o[1], b.z - a.z};
        float len = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]) + 1e-5f;
        for (int i = 0; i < 3; i++) d[i] /= len;
        return rayWall(o, d, len) >= len - .01f;
    }
    public float[] freeSpot(Random r, float cx, float cz, float rad) {
        for (int i = 0; i < 60; i++) {
            float x = Math.max(-size + 2, Math.min(size - 2, cx + (r.nextFloat() * 2 - 1) * rad));
            float z = Math.max(-size + 2, Math.min(size - 2, cz + (r.nextFloat() * 2 - 1) * rad));
            if (!blocked(x, 0, z)) return new float[]{x, z};
        }
        return new float[]{cx, cz};
    }
}
