package com.godfire.game;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Menggambar dunia 3D dengan OpenGL ES 2.0. */
final class Renderer3D implements GLSurfaceView.Renderer {
    private static final float[] SKY = {.53f, .73f, .91f};
    private final Game game;
    /** Matriks view-projection terakhir, dipakai HUD untuk label nama. */
    final float[] viewProj = new float[16];
    private final float[] proj = new float[16], view = new float[16], model = new float[16], mvp = new float[16], base = new float[16];
    private int program, uMvp, uModel, uEye, uTint, aPos, aNormal, aColor;
    private int cubeVbo, mapVbo, mapCount, zoneVbo, zoneCount, width = 1, height = 1;
    private float fov = 75, spin;
    private final Map<Integer, float[]> smooth = new HashMap<>(); // x,y,z,fase jalan
    private final FloatBuffer line = buffer(12);

    Renderer3D(Game game) { this.game = game; }

    private static FloatBuffer buffer(int floats) { return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        String vs = "uniform mat4 uMvp,uModel;uniform vec3 uEye;attribute vec3 aPos,aNormal,aColor;varying vec3 vColor;varying float vFog;"
                + "void main(){gl_Position=uMvp*vec4(aPos,1.0);vec3 n=normalize(mat3(uModel)*aNormal);"
                + "vColor=aColor*(0.62+0.45*max(dot(n,vec3(0.37,0.84,0.39)),0.0));"
                + "vFog=clamp((distance((uModel*vec4(aPos,1.0)).xyz,uEye)-45.0)/110.0,0.0,1.0);}";
        String fs = "precision mediump float;uniform vec4 uTint;varying vec3 vColor;varying float vFog;"
                + "void main(){gl_FragColor=vec4(mix(vColor*uTint.rgb,vec3(0.53,0.73,0.91),vFog),uTint.a);}";
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vs));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fs));
        GLES20.glLinkProgram(program);
        uMvp = GLES20.glGetUniformLocation(program, "uMvp"); uModel = GLES20.glGetUniformLocation(program, "uModel");
        uEye = GLES20.glGetUniformLocation(program, "uEye"); uTint = GLES20.glGetUniformLocation(program, "uTint");
        aPos = GLES20.glGetAttribLocation(program, "aPos"); aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        aColor = GLES20.glGetAttribLocation(program, "aColor");

        float[] cube = new float[36 * 9];
        writeBox(cube, 0, -.5f, -.5f, -.5f, .5f, .5f, .5f, 0xffffffff);
        cubeVbo = vbo(cube);

        World w = game.world;
        int grid = (int) (w.size / 4);
        float[] map = new float[(w.boxes.size() + grid * grid * 4) * 36 * 9];
        int off = 0;
        float cell = w.size * 2 / (grid * 2);
        for (int i = 0; i < grid * 2; i++)
            for (int k = 0; k < grid * 2; k++) {
                float x = -w.size + i * cell, z = -w.size + k * cell;
                off = writeQuad(map, off, x, z, x + cell, z + cell, (i + k) % 2 == 0 ? 0xff6a9a4b : 0xff649246);
            }
        for (World.Box b : w.boxes) off = writeBox(map, off, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1, 0xff000000 | b.color);
        mapVbo = vbo(map); mapCount = off / 9;

        int seg = 48;
        float[] zone = new float[seg * 6 * 9];
        int z = 0;
        for (int i = 0; i < seg; i++) {
            double a = i * 2 * Math.PI / seg, b = (i + 1) * 2 * Math.PI / seg;
            float x0 = (float) Math.cos(a), z0 = (float) Math.sin(a), x1 = (float) Math.cos(b), z1 = (float) Math.sin(b);
            float[][] p = {{x0, 0, z0}, {x1, 0, z1}, {x1, 30, z1}, {x0, 0, z0}, {x1, 30, z1}, {x0, 30, z0}};
            for (float[] v : p) z = vertex(zone, z, v[0], v[1], v[2], 0, 1, 0, 0xffff5a1f);
        }
        zoneVbo = vbo(zone); zoneCount = seg * 6;
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }
    private static int shader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = {0};
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(s));
        return s;
    }
    private static int vbo(float[] data) {
        int[] id = {0};
        GLES20.glGenBuffers(1, id, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0]);
        FloatBuffer b = buffer(data.length);
        b.put(data).position(0);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.length * 4, b, GLES20.GL_STATIC_DRAW);
        return id[0];
    }
    private static int vertex(float[] a, int o, float x, float y, float z, float nx, float ny, float nz, int c) {
        a[o++] = x; a[o++] = y; a[o++] = z; a[o++] = nx; a[o++] = ny; a[o++] = nz;
        a[o++] = (c >> 16 & 255) / 255f; a[o++] = (c >> 8 & 255) / 255f; a[o++] = (c & 255) / 255f;
        return o;
    }
    private static int writeQuad(float[] a, int o, float x0, float z0, float x1, float z1, int c) {
        float[][] p = {{x0, z0}, {x0, z1}, {x1, z1}, {x0, z0}, {x1, z1}, {x1, z0}};
        for (float[] v : p) o = vertex(a, o, v[0], 0, v[1], 0, 1, 0, c);
        return o;
    }
    private static int writeBox(float[] a, int o, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        float[][] v = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{1, 0, 3, 2, 0, 0, -1}, {4, 5, 6, 7, 0, 0, 1}, {0, 4, 7, 3, -1, 0, 0}, {5, 1, 2, 6, 1, 0, 0}, {3, 7, 6, 2, 0, 1, 0}, {0, 1, 5, 4, 0, -1, 0}};
        for (int[] f : faces)
            for (int k : new int[]{0, 1, 2, 0, 2, 3}) o = vertex(a, o, v[f[k]][0], v[f[k]][1], v[f[k]][2], f[4], f[5], f[6], c);
        return o;
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { width = w; height = h; GLES20.glViewport(0, 0, w, h); }

    private void bind(int vbo, boolean colored) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
        GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 36, 0);
        GLES20.glEnableVertexAttribArray(aNormal); GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 36, 12);
        if (colored) { GLES20.glEnableVertexAttribArray(aColor); GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, 36, 24); }
        else GLES20.glDisableVertexAttribArray(aColor);
    }
    private void matrices(float[] m) {
        Matrix.multiplyMM(mvp, 0, viewProj, 0, m, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(uModel, 1, false, m, 0);
    }
    /** Kotak pada posisi lokal (x,y,z) di dalam matriks induk. Panggil setelah bind(cubeVbo,false). */
    private void box(float[] parent, float w, float h, float d, int c, float x, float y, float z) {
        System.arraycopy(parent, 0, model, 0, 16);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, w, h, d);
        GLES20.glVertexAttrib3f(aColor, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
        matrices(model);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }
    private void gun(float[] m, int type, int skin) {
        int c = skin >= 0 && skin < Data.SKINS.length ? Data.SKINS[skin].color : 0xff2b2f36;
        float len = Data.LEN[type];
        box(m, .09f, .13f, len, c, 0, 0, -len / 2);
        box(m, .05f, .05f, len * .5f, 0xff14171c, 0, .03f, -len * 1.2f);
        box(m, .07f, .18f, .1f, 0xff14171c, 0, -.13f, -.08f);
        if (type != Data.PISTOL) box(m, .08f, .1f, .25f, c, 0, -.02f, .12f);
        if (type == Data.AR || type == Data.SMG) box(m, .06f, .2f, .1f, 0xff14171c, 0, -.14f, -len * .55f);
        if (type == Data.SNIPER) box(m, .08f, .08f, .35f, 0xff111111, 0, .12f, -len * .45f);
    }

    @Override public void onDrawFrame(GL10 gl) {
        GLES20.glClearColor(SKY[0], SKY[1], SKY[2], 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        synchronized (game) { draw(); }
    }
    private void draw() {
        Actor self = game.self, eye = self;
        if (!self.alive)
            for (Actor a : game.actors) if (a.alive && (game.mode == Data.BR || a.team == self.team)) { eye = a; break; }
        float want = game.ads ? (self.gun() == Data.SNIPER ? 22 : 52) : 75;
        fov += (want - fov) * .25f;
        Matrix.perspectiveM(proj, 0, fov, (float) width / height, .05f, 400);
        Matrix.setIdentityM(view, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(self.alive ? -self.pitch : .15), 1, 0, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(-(self.alive ? self.yaw : eye.yaw)), 0, 1, 0);
        Matrix.translateM(view, 0, -eye.x, -(eye.y + 1.6f), -eye.z);
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0);

        GLES20.glUseProgram(program);
        GLES20.glUniform3f(uEye, eye.x, eye.y + 1.6f, eye.z);
        GLES20.glUniform4f(uTint, 1, 1, 1, 1);
        Matrix.setIdentityM(base, 0);
        bind(mapVbo, true);
        matrices(base);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mapCount);

        bind(cubeVbo, false);
        spin += 2;
        float[] m = new float[16];
        for (Game.Loot l : game.loot) {
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, l.x, .55f, l.z);
            box(m, .08f, 1.6f, .08f, 0xffffd54a, 0, 1.1f, 0);
            Matrix.rotateM(m, 0, spin, 0, 1, 0);
            if (l.kind == Data.MED) { box(m, .6f, .35f, .45f, 0xffffffff, 0, 0, 0); box(m, .3f, .37f, .1f, 0xffe53935, 0, 0, 0); box(m, .1f, .37f, .3f, 0xffe53935, 0, 0, 0); }
            else if (l.kind == Data.ARMOR) box(m, .6f, .65f, .25f, 0xff3fa9ff, 0, 0, 0);
            else gun(m, l.kind, -1);
        }
        for (Actor a : game.actors) {
            float[] s = smooth.get(a.id);
            if (s == null || Math.hypot(a.x - s[0], a.z - s[2]) > 4) smooth.put(a.id, s = new float[]{a.x, a.y, a.z, 0});
            float dx = (a.x - s[0]) * .35f, dz = (a.z - s[2]) * .35f;
            s[0] += dx; s[1] += (a.y - s[1]) * .35f; s[2] += dz;
            s[3] = Math.hypot(dx, dz) > .008 ? s[3] + .2f : 0;
            if (!a.alive || a == self) continue;
            boolean mate = game.mode == Data.TDM && a.team == self.team;
            int shirt = a.skinChar >= 0 && a.skinChar < Data.SKINS.length ? Data.SKINS[a.skinChar].color : mate ? 0xff2f6fed : 0xffd63a3a;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, s[0], s[1], s[2]);
            Matrix.rotateM(m, 0, (float) Math.toDegrees(a.yaw), 0, 1, 0);
            float swing = (float) Math.sin(s[3]) * .25f;
            box(m, .28f, .75f, .3f, 0xff333a48, -.17f, .37f, swing);
            box(m, .28f, .75f, .3f, 0xff333a48, .17f, .37f, -swing);
            box(m, .72f, .7f, .4f, shirt, 0, 1.1f, 0);
            box(m, .44f, .44f, .44f, 0xffe0ac7e, 0, 1.68f, 0);
            box(m, .48f, .14f, .48f, mate ? 0xff2f6fed : 0xffd63a3a, 0, 1.93f, 0);
            box(m, .2f, .2f, .55f, shirt, .44f, 1.2f, -.2f);
            Matrix.translateM(m, 0, .34f, 1.2f, -.4f);
            Matrix.rotateM(m, 0, (float) Math.toDegrees(a.pitch), 1, 0, 0);
            gun(m, a.gun(), a.skinGun);
        }

        GLES20.glDisableVertexAttribArray(aNormal);
        GLES20.glVertexAttrib3f(aNormal, 0, 1, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glVertexAttrib3f(aColor, 1, .88f, .5f);
        matrices(base);
        GLES20.glLineWidth(3);
        for (Game.Tracer t : game.tracers) {
            line.position(0); line.put(t.a).put(t.b).position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, line);
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, 2);
        }

        if (game.mode == Data.BR) {
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            GLES20.glUniform4f(uTint, 1, 1, 1, .3f);
            bind(zoneVbo, true);
            Matrix.setIdentityM(m, 0);
            Matrix.scaleM(m, 0, game.zoneR, 1, game.zoneR);
            matrices(m);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, zoneCount);
            GLES20.glUniform4f(uTint, 1, 1, 1, 1);
            GLES20.glDepthMask(true);
            GLES20.glDisable(GLES20.GL_BLEND);
        }

        // senjata di tangan
        if (self.alive && !(game.ads && self.gun() == Data.SNIPER)) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
            float[] keep = viewProj.clone();
            Matrix.perspectiveM(viewProj, 0, 70, (float) width / height, .05f, 10);
            GLES20.glUniform3f(uEye, 0, 0, 0);
            bind(cubeVbo, false);
            boolean reloading = game.reload > 0;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, game.ads ? 0 : .24f, (game.ads ? -.16f : -.24f) - (reloading ? .18f : 0), -.42f + game.kick * .08f);
            Matrix.rotateM(m, 0, game.kick * 7 - (reloading ? 35 : 0), 1, 0, 0);
            gun(m, self.gun(), self.skinGun);
            System.arraycopy(keep, 0, viewProj, 0, 16);
        }
    }
}
