package com.godfire.game;

import java.util.Arrays;

/** Penggambar segitiga sederhana dengan z-buffer, untuk karakter di lobby (tanpa OpenGL). */
public final class Raster {
    public final int width, height;
    public final int[] pixels; // ARGB
    private final float[] depth;

    public Raster(int width, int height) {
        this.width = width; this.height = height;
        pixels = new int[width * height];
        depth = new float[width * height];
    }
    public void clear() { Arrays.fill(pixels, 0); Arrays.fill(depth, Float.MAX_VALUE); }

    /**
     * p = 3 titik layar {x, y, jauh}; shade = terang tiap titik (0..1.3); rgb = warna 0xRRGGBB.
     * Kalau tex != null, warnanya diambil dari tekstur dengan uv tiap titik.
     */
    public void triangle(float[] p, float[] shade, int rgb, int[] tex, int texSize, float[] uv) {
        float area = (p[3] - p[0]) * (p[7] - p[1]) - (p[6] - p[0]) * (p[4] - p[1]);
        if (Math.abs(area) < 1e-4f) return;
        int x0 = Math.max(0, (int) Math.floor(Math.min(p[0], Math.min(p[3], p[6])))), x1 = Math.min(width - 1, (int) Math.ceil(Math.max(p[0], Math.max(p[3], p[6]))));
        int y0 = Math.max(0, (int) Math.floor(Math.min(p[1], Math.min(p[4], p[7])))), y1 = Math.min(height - 1, (int) Math.ceil(Math.max(p[1], Math.max(p[4], p[7]))));
        float inv = 1 / area;
        for (int y = y0; y <= y1; y++) {
            float py = y + .5f;
            for (int x = x0; x <= x1; x++) {
                float px = x + .5f;
                float b = ((px - p[0]) * (p[7] - p[1]) - (p[6] - p[0]) * (py - p[1])) * inv;
                float c = ((p[3] - p[0]) * (py - p[1]) - (px - p[0]) * (p[4] - p[1])) * inv;
                float a = 1 - b - c;
                if (a < -.001f || b < -.001f || c < -.001f) continue;
                float z = a * p[2] + b * p[5] + c * p[8];
                int at = y * width + x;
                if (z >= depth[at]) continue;
                depth[at] = z;
                int color = rgb;
                if (tex != null) {
                    int u = (int) ((a * uv[0] + b * uv[2] + c * uv[4]) * texSize), v = (int) ((a * uv[1] + b * uv[3] + c * uv[5]) * texSize);
                    color = tex[Math.floorMod(v, texSize) * texSize + Math.floorMod(u, texSize)];
                }
                float l = a * shade[0] + b * shade[1] + c * shade[2];
                int r = Math.min(255, (int) (((color >> 16) & 255) * l)), g = Math.min(255, (int) (((color >> 8) & 255) * l)), bl = Math.min(255, (int) ((color & 255) * l));
                pixels[at] = 0xff000000 | r << 16 | g << 8 | bl;
            }
        }
    }

    /** Menggambar mesh yang diputar yaw, dengan perspektif lembut seperti di lobby. */
    public void mesh(Body.Mesh m, float yaw, float lift, float sway, float scale, float cx, float floor, int[] tex, int texSize) {
        mesh(m, yaw, lift, sway, scale, cx, floor, tex, texSize, 0, 0, 0);
    }
    /** twirl memutar mesh di sekitar sumbu x pada titik (pivotY, pivotZ); dipakai untuk memutar senjata. */
    public void mesh(Body.Mesh m, float yaw, float lift, float sway, float scale, float cx, float floor, int[] tex, int texSize, float twirl, float pivotY, float pivotZ) {
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        float[] p = new float[9], shade = new float[3], uv = new float[6], v = m.v;
        for (int t = 0; t < m.size; t += Body.Mesh.STRIDE * 3) {
            float nx0 = v[t + 3], ny0 = v[t + 4], nz0 = v[t + 5];
            boolean sideX = Math.abs(nx0) > .6f, sideY = Math.abs(ny0) > .6f;
            for (int k = 0; k < 3; k++) {
                int i = t + k * Body.Mesh.STRIDE;
                float x = v[i] + sway, y = v[i + 1], z = v[i + 2];
                if (twirl != 0) {
                    float py = y - pivotY, pz = z - pivotZ, c0 = (float) Math.cos(twirl), s0 = (float) Math.sin(twirl);
                    y = pivotY + py * c0 - pz * s0; z = pivotZ + py * s0 + pz * c0;
                }
                y += lift;
                float rx = x * cos + z * sin, rz = -x * sin + z * cos, persp = 6f / (6f + rz);
                p[k * 3] = cx + rx * scale * persp;
                p[k * 3 + 1] = floor - ((y - 1.1f) * persp + 1.1f - rz * .12f) * scale;
                p[k * 3 + 2] = rz;
                float nx = v[i + 3] * cos + v[i + 5] * sin, ny = v[i + 4], nz = -v[i + 3] * sin + v[i + 5] * cos;
                float key = Math.max(0, -nx * .42f + ny * .6f - nz * .68f), rim = Math.max(0, nx * .8f + ny * .2f + nz * .55f);
                shade[k] = .55f + .55f * key + .3f * rim * rim;
                uv[k * 2] = (sideX ? v[i + 2] : v[i]) * 1.6f;
                uv[k * 2 + 1] = (sideY ? v[i + 2] : -v[i + 1]) * 1.6f;
            }
            int rgb = (int) (v[t + 6] * 255 + .5f) << 16 | (int) (v[t + 7] * 255 + .5f) << 8 | (int) (v[t + 8] * 255 + .5f);
            triangle(p, shade, rgb, tex, texSize, uv);
        }
    }
}
