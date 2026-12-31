package com.godfire.game;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Menggambar dunia 3D dengan OpenGL ES 2.0. */
final class Renderer3D implements GLSurfaceView.Renderer {
    private static final float[] NIGHT_SKY = {.02f, .03f, .09f}, NIGHT_LIGHT = {.45f, .5f, .75f};
    private static final float[][] SKY = {{.53f, .73f, .91f}, {.85f, .5f, .32f}, {.07f, .1f, .2f}};
    private static final float[][] LIGHT = {{1, 1, 1}, {1.1f, .82f, .68f}, {.45f, .52f, .72f}};
    private int uSky, uLight;
    private final Game game;
    /** Matriks view-projection terakhir, dipakai HUD untuk label nama. */
    final float[] viewProj = new float[16];
    private final float[] proj = new float[16], view = new float[16], model = new float[16], mvp = new float[16], base = new float[16];
    private int uFog, program, uMvp, uModel, uEye, uTint, aPos, aNormal, aColor;
    private int cubeVbo, mapVbo, zoneVbo, zoneCount, width = 1, height = 1;
    private float fov = 75, spin, eyeHeight = 1.6f;
    private final Map<Integer, float[]> smooth = new HashMap<>(); // x,y,z,fase jalan
    private final FloatBuffer line = buffer(12);

    private int uScale, uTex, white;
    private final Map<String, Integer> textures = new HashMap<>();
    private final int[] mapStart = new int[5], mapLength = new int[5];
    private static final String[] MAP_TEX = {"tex_grass", "tex_brick", "tex_concrete", "tex_wood", "tex_leaves"};

    Renderer3D(Game game) { this.game = game; }
    /** Jarak mulai dan panjang kabut; grafis rendah memakai kabut lebih dekat. */
    float fogStart = 45, fogSpan = 110;

    private int texture(String name) {
        Integer have = textures.get(name);
        if (have != null) return have;
        int[] id = {0};
        GLES20.glGenTextures(1, id, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
        Bitmap b;
        if (name.equals("white")) { b = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888); b.eraseColor(-1); }
        else b = Art.get(name);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        b.recycle();
        textures.put(name, id[0]);
        return id[0];
    }
    private void use(int id) { GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id); }
    private static int material(int color) {
        switch (color) {
            case 0xb5651d: case 0xa8763e: case 0x6d597a: return 1;
            case 0x9c6b30: case 0x7a5230: case 0x6b4226: case World.ROOF: case World.FLOOR: return 3;
            case 0x2f7d32: return 4;
            default: return 2;
        }
    }

    private static FloatBuffer buffer(int floats) { return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        moving = null; bodies.clear(); // konteks GL baru: buffer lama hilang
        String vs = "uniform mat4 uMvp,uModel;uniform vec3 uEye,uScale;uniform vec2 uRange;attribute vec3 aPos,aNormal,aColor;varying vec3 vColor;varying float vFog;varying vec2 vUv;"
                + "void main(){gl_Position=uMvp*vec4(aPos,1.0);vec3 n=normalize(mat3(uModel)*aNormal);"
                + "vec3 p=aPos*uScale;vec3 a=abs(aNormal);vUv=a.y>0.5?p.xz:(a.x>0.5?vec2(p.z,-p.y):vec2(p.x,-p.y));"
                + "vColor=aColor*(0.62+0.45*max(dot(n,vec3(0.37,0.84,0.39)),0.0));"
                + "vFog=clamp((distance((uModel*vec4(aPos,1.0)).xyz,uEye)-uRange.x)/uRange.y,0.0,1.0);}";
        String fs = "precision mediump float;uniform vec4 uTint;uniform sampler2D uTex;varying vec3 vColor;varying float vFog;varying vec2 vUv;uniform float uFog;uniform vec3 uSky,uLight;"
                + "void main(){gl_FragColor=vec4(mix(texture2D(uTex,vUv).rgb*vColor*uTint.rgb*uLight,uSky,vFog*uFog),uTint.a);}";
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vs));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fs));
        GLES20.glLinkProgram(program);
        uFog = GLES20.glGetUniformLocation(program, "uFog");
        uSky = GLES20.glGetUniformLocation(program, "uSky"); uLight = GLES20.glGetUniformLocation(program, "uLight");
        uMvp = GLES20.glGetUniformLocation(program, "uMvp"); uModel = GLES20.glGetUniformLocation(program, "uModel");
        uEye = GLES20.glGetUniformLocation(program, "uEye"); uTint = GLES20.glGetUniformLocation(program, "uTint");
        aPos = GLES20.glGetAttribLocation(program, "aPos"); aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        aColor = GLES20.glGetAttribLocation(program, "aColor");
        uScale = GLES20.glGetUniformLocation(program, "uScale"); uTex = GLES20.glGetUniformLocation(program, "uTex");
        textures.clear();
        white = texture("white");

        float[] cube = new float[36 * 9];
        writeBox(cube, 0, -.5f, -.5f, -.5f, .5f, .5f, .5f, 0xffffffff);
        cubeVbo = vbo(cube);
        Body.Mesh soft = new Body.Mesh();
        Body.box(soft, 0xffffff, 0, 0, 0, .5f, .5f, .5f);
        round = upload(soft);
        bodies.clear();

        World w = game.world;
        int tiles = (int) (w.size / 4);
        float[] map = new float[(w.boxes.size() * 36 + tiles * tiles * 6) * 9];
        int off = 0;
        for (int mat = 0; mat < 5; mat++) {
            mapStart[mat] = off / 9;
            if (mat == 0) {
                float cell = w.size * 2 / tiles;
                for (int i = 0; i < tiles; i++)
                    for (int k = 0; k < tiles; k++)
                        off = writeQuad(map, off, -w.size + i * cell, -w.size + k * cell, -w.size + (i + 1) * cell, -w.size + (k + 1) * cell, 0xffffffff);
            }
            else for (World.Box b : w.boxes) {
                if (b.color == World.GLOO || material(b.color) != mat) continue;
                // warna asli dicampur putih supaya teksturnya tetap terlihat
                int c = mat == 1 && b.color == 0x6d597a ? 0xffb9a6d8 : mat == 2 && b.color == 0x4a5568 ? 0xff9aa6bd : b.color == World.ROOF ? 0xffd0604e : 0xffffffff;
                off = writeBox(map, off, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1, c);
            }
            mapLength[mat] = off / 9 - mapStart[mat];
        }
        mapVbo = vbo(map);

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
        GLES20.glUniform3f(uScale, w * 2.2f, h * 2.2f, d * 2.2f);
        GLES20.glVertexAttrib3f(aColor, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
        matrices(model);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, roundCount);
    }
    private int roundCount = 36;
    private int[] round;
    /** Tas P3K: badan merah, tutup, pegangan, pengunci, dan lambang putih di depan-belakang-atas. */
    private void medkit(float[] m) {
        box(m, .72f, .42f, .34f, 0xffd32f2f, 0, 0, 0);
        box(m, .74f, .05f, .36f, 0xff8e1b1b, 0, .09f, 0);
        box(m, .05f, .12f, .08f, 0xff20242c, -.13f, .26f, 0);
        box(m, .05f, .12f, .08f, 0xff20242c, .13f, .26f, 0);
        box(m, .31f, .05f, .08f, 0xff20242c, 0, .33f, 0);
        for (int s = -1; s <= 1; s += 2) {
            box(m, .08f, .09f, .02f, 0xffffc107, s * .24f, .09f, .185f);
            box(m, .08f, .09f, .02f, 0xffffc107, s * .24f, .09f, -.185f);
            box(m, .22f, .07f, .02f, 0xffffffff, 0, -.07f, s * .176f);
            box(m, .07f, .22f, .02f, 0xffffffff, 0, -.07f, s * .176f);
        }
        box(m, .24f, .02f, .08f, 0xffffffff, 0, .215f, 0);
        box(m, .08f, .02f, .24f, 0xffffffff, 0, .215f, 0);
    }
    private boolean skinned(int skin) { return Data.patterned(skin); }
    private void part(float[] m, int skin, float w, float h, float d, float x, float y, float z) {
        if (skinned(skin)) use(texture("pat_" + skin));
        box(m, w, h, d, skinned(skin) ? 0xffffffff : 0xff2b2f36, x, y, z);
        use(white);
    }
    private void gun(float[] m, int type, int skin) {
        float len = Data.LEN[type];
        int cls = Data.CLS[type];
        part(m, skin, .09f, .13f, len, 0, 0, -len / 2);
        box(m, .05f, .05f, len * .5f, 0xff14171c, 0, .03f, -len * 1.2f);
        box(m, .07f, .18f, .1f, 0xff14171c, 0, -.13f, -.08f);
        if (cls != Data.PISTOL) part(m, skin, .08f, .1f, .25f, 0, -.02f, .12f);
        if (cls == Data.AR || cls == Data.SMG) box(m, .06f, .2f, .1f, 0xff14171c, 0, -.14f, -len * .55f);
        if (cls == Data.SHOTGUN) box(m, .07f, .07f, len * .6f, 0xff5a3a1a, 0, -.07f, -len * .75f);
        if (cls == Data.SNIPER) box(m, .08f, .08f, .35f, 0xff111111, 0, .12f, -len * .45f);
    }

    /** Model karakter yang sudah dikirim ke GPU: {vbo, jumlah titik} untuk badan, kain, kaki kiri, kaki kanan. */
    private final Map<String, int[][]> bodies = new HashMap<>();
    private int[][] body(Actor a, boolean mate) {
        String key = a.kind + ":" + a.skinChar + ":" + mate + ":" + a.crouch + ":" + Arrays.toString(Arrays.copyOf(a.look, Data.PARTS));
        int[][] have = bodies.get(key);
        if (have != null) return have;
        Body.Model model3 = Body.build(style(a, mate));
        have = new int[][]{upload(model3.upper), upload(model3.cloth), upload(model3.legL), upload(model3.legR)};
        bodies.put(key, have);
        return have;
    }
    private Body.Style style(Actor a, boolean mate) {
        Body.Style style = a.kind < 2 ? Body.style(a.skinChar, a.look) : new Body.Style();
        style.team = mate ? 0x2f6fed : 0xd63a3a;
        style.shirt = skinned(a.skinChar) ? 0xffffff : style.team;
        style.zombie = a.kind >= 2 ? a.kind - 1 : 0;
        style.crouch = a.crouch && a.kind < 2;
        return style;
    }
    /** Badan yang sedang emot dibentuk ulang tiap frame ke empat buffer bersama. */
    private int[] moving;
    private int[][] posed(Actor a, boolean mate, Emote.Pose pose) {
        if (moving == null) { moving = new int[4]; GLES20.glGenBuffers(4, moving, 0); }
        Body.Style st = style(a, mate);
        st.pose = pose; st.crouch = false;
        Body.Model model = Body.build(st);
        Body.Mesh[] mesh = {model.upper, model.cloth, model.legL, model.legR};
        int[][] out = new int[4][];
        for (int i = 0; i < 4; i++) {
            FloatBuffer b = buffer(mesh[i].size);
            b.put(mesh[i].v, 0, mesh[i].size).position(0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, moving[i]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh[i].size * 4, b, GLES20.GL_DYNAMIC_DRAW);
            out[i] = new int[]{moving[i], mesh[i].count()};
        }
        return out;
    }
    private int[] upload(Body.Mesh mesh) { return new int[]{vbo(Arrays.copyOf(mesh.v, mesh.size)), mesh.count()}; }
    private void part(int[] mesh, float[] at, boolean colored) {
        bind(mesh[0], colored);
        matrices(at);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh[1]);
    }
    private final float[] leg = new float[16];
    /** m = posisi kaki karakter; swing = ayunan langkah dalam derajat. */
    private void character(float[] m, Actor a, int[][] mesh, float swing, boolean colored, Emote.Pose pose) {
        GLES20.glUniform3f(uScale, 2.2f, 2.2f, 2.2f);
        for (int side = 0; side < 2; side++) {
            System.arraycopy(m, 0, leg, 0, 16);
            Matrix.translateM(leg, 0, 0, Body.HIP, 0);
            float angle = pose == null ? (side == 0 ? swing : -swing)
                    : (float) Math.toDegrees((pose.flip ? pose.lean : 0) + (side == 0 ? pose.legL : pose.legR));
            Matrix.rotateM(leg, 0, angle, 1, 0, 0);
            Matrix.translateM(leg, 0, 0, -Body.HIP, 0);
            part(mesh[2 + side], leg, colored);
        }
        System.arraycopy(m, 0, leg, 0, 16);
        if (pose != null) {
            Matrix.translateM(leg, 0, 0, Body.HIP, 0);
            Matrix.rotateM(leg, 0, (float) Math.toDegrees(pose.lean), 1, 0, 0);
            Matrix.translateM(leg, 0, 0, -Body.HIP, 0);
        } else if (a.crouch && a.kind < 2) Matrix.translateM(leg, 0, 0, -.42f, 0);
        part(mesh[0], leg, colored);
        boolean cloth = colored && a.kind < 2 && skinned(a.skinChar);
        if (cloth) use(texture("pat_" + a.skinChar));
        part(mesh[1], leg, colored);
        if (cloth) use(white);
    }
    private void pet(float[] m, Actor a, float[] s) {
        // punya sendiri digambar di depan supaya terlihat; punya orang lain di samping belakang
        float ahead = a == game.self ? 3.4f : -.7f, side = a == game.self ? 2.1f : .8f;
        float sin = (float) Math.sin(a.yaw), cos = (float) Math.cos(a.yaw);
        float fly = Pets.flies(a.skinPet) ? (a == game.self ? .35f : 1.1f) + (float) Math.sin(spin * .05f) * .12f : (float) Math.abs(Math.sin(s[3] * 1.5f)) * .12f;
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, s[0] - sin * ahead + cos * side, s[1] + fly, s[2] - cos * ahead - sin * side);
        Matrix.rotateM(m, 0, (float) Math.toDegrees(a.yaw), 0, 1, 0);
        // bagian pet memakai bentuk tumpul supaya tidak kotak-kotak
        bind(round[0], false);
        roundCount = round[1];
        for (float[] b : Pets.boxes(a.skinPet)) box(m, b[3] * 1.1f, b[4] * 1.1f, b[5] * 1.1f, Pets.color(b), b[0], b[1], b[2]);
        roundCount = 36;
        bind(cubeVbo, false);
    }
    private void sprays() {
        if (game.sprays.isEmpty()) return;
        bind(cubeVbo, false);
        for (Game.Spray s : game.sprays) {
            use(sprayTexture(game.actors.get(s.actor).name));
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, s.x, s.y, s.z);
            Matrix.rotateM(model, 0, (float) Math.toDegrees(Math.atan2(s.nx, s.nz)), 0, 1, 0);
            Matrix.scaleM(model, 0, 1.5f, 1.5f, .02f);
            GLES20.glUniform3f(uScale, 1, 1, 1);
            GLES20.glVertexAttrib3f(aColor, 1, 1, 1);
            matrices(model);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
        }
        use(white);
    }
    /** Poster "GODFIRE + nama"; digeser setengah karena koordinat tekstur mulai dari tengah. */
    private int sprayTexture(String name) {
        String key = "spray:" + name;
        Integer have = textures.get(key);
        if (have != null) return have;
        Bitmap art = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xff14080a);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(10); p.setColor(0xffffb000); c.drawRect(8, 8, 248, 248, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        p.setColor(0xffff5a00); c.drawCircle(128, 76, 34, p);
        p.setColor(0xffffd54a); c.drawCircle(128, 86, 18, p);
        p.setTextSize(46); c.drawText("GODFIRE", 128, 164, p);
        p.setColor(Color.WHITE); p.setTextSize(30); c.drawText(name, 128, 214, p);
        Bitmap rolled = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas r = new Canvas(rolled);
        for (int x = -128; x <= 128; x += 256) for (int y = -128; y <= 128; y += 256) r.drawBitmap(art, x, y, null);
        int[] id = {0};
        GLES20.glGenTextures(1, id, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, rolled, 0);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        textures.put(key, id[0]);
        return id[0];
    }
    /** Perisai dan asap emas, digambar tembus pandang. */
    private void effects() {
        if (game.effects.isEmpty()) return;
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDepthMask(false);
        bind(cubeVbo, false);
        use(white);
        float[] m = new float[16];
        for (Game.Effect e : game.effects) {
            Matrix.setIdentityM(m, 0);
            if (e.type == 2) {
                if (e.actor < 0 || e.actor >= game.actors.size() || game.actors.get(e.actor) == game.viewer()) continue;
                Actor a = game.actors.get(e.actor);
                Matrix.translateM(m, 0, a.x, a.y, a.z);
                GLES20.glUniform4f(uTint, 1, 1, 1, .3f);
                box(m, 1.5f * a.scale, 2.3f * a.scale, 1.5f * a.scale, 0xff40c8ff, 0, 1.1f * a.scale, 0);
            } else {
                Matrix.translateM(m, 0, e.x, 0, e.z);
                GLES20.glUniform4f(uTint, 1, 1, 1, Math.min(.5f, e.life * .25f));
                for (int k = 0; k < 14; k++) {
                    float turn = k * 2.4f + spin * .004f, far = .4f + (k % 4) * .65f, size = 1.3f + (k % 3) * .45f;
                    box(m, size, size, size, k % 2 == 0 ? 0xffffc830 : 0xffe0a020, (float) Math.cos(turn) * far, .7f + (k % 5) * .35f, (float) Math.sin(turn) * far);
                }
            }
        }
        GLES20.glUniform4f(uTint, 1, 1, 1, 1);
        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
    }
    @Override public void onDrawFrame(GL10 gl) {
        float[] sky = game.cheats.get(Cheats.VIS, Cheats.NIGHT) ? NIGHT_SKY : SKY[game.weather];
        GLES20.glClearColor(sky[0], sky[1], sky[2], 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        synchronized (game) { draw(); }
    }
    private void draw() {
        Actor self = game.self, eye = game.viewer();
        Game.Killcam cam = game.killcam;
        float[] past = cam == null ? null : cam.frames.get(Math.min(cam.frames.size() - 1, (int) (cam.time * 15)));
        float[] at = eye == self ? null : smooth.get(eye.id);
        eyeHeight += (World.eye(eye) - eyeHeight) * .3f;
        float ex = at == null ? eye.x : at[0], ey = (at == null ? eye.y : at[1]) + eyeHeight, ez = at == null ? eye.z : at[2];
        float want = game.ads ? (Data.CLS[self.gun()] == Data.SNIPER ? 22 : 52) : game.cheats.get(Cheats.VIS, 8) ? 100 : 75;
        fov += (want - fov) * .25f;
        Matrix.perspectiveM(proj, 0, fov, (float) width / height, .05f, 400);
        float pitch = eye.pitch, yaw = eye.yaw;
        if (past != null) { // lihat dari mata pembunuh ke arah kita
            int k = cam.killer * 5, v = cam.victim * 5;
            ex = past[k]; ey = past[k + 1] + 1.6f; ez = past[k + 2];
            float dx = past[v] - ex, dz = past[v + 2] - ez;
            yaw = (float) Math.atan2(-dx, -dz);
            pitch = (float) Math.atan2(past[v + 1] + 1 - ey, Math.hypot(dx, dz) + .01f);
        }
        boolean dancing = past == null && eye == self && self.alive && self.emote >= 0;
        if (dancing) { // kamera mundur ke depan karakter, tidak menembus tembok
            float fx = -(float) Math.sin(yaw), fz = -(float) Math.cos(yaw), far = .9f;
            while (far < 3.6f && !game.world.blocked(self.x + fx * (far + .3f), self.y + .6f, self.z + fz * (far + .3f))) far += .2f;
            ex = self.x + fx * far; ez = self.z + fz * far; ey = self.y + 1.55f;
            yaw += (float) Math.PI; pitch = -.14f;
        }
        Matrix.setIdentityM(view, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(-pitch), 1, 0, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(-yaw), 0, 1, 0);
        Matrix.translateM(view, 0, -ex, -ey, -ez);
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0);

        GLES20.glUseProgram(program);
        GLES20.glUniform3fv(uSky, 1, game.cheats.get(Cheats.VIS, Cheats.NIGHT) ? NIGHT_SKY : SKY[game.weather], 0);
        GLES20.glUniform3fv(uLight, 1, game.cheats.get(Cheats.VIS, Cheats.NIGHT) ? NIGHT_LIGHT : LIGHT[game.weather], 0);
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uRange"), fogStart, fogSpan);
        GLES20.glUniform1f(uFog, game.cheats.get(Cheats.VIS, 9) ? 0 : 1);
        GLES20.glUniform3f(uEye, ex, ey, ez);
        GLES20.glUniform4f(uTint, 1, 1, 1, 1);
        Matrix.setIdentityM(base, 0);
        GLES20.glUniform1i(uTex, 0);
        bind(mapVbo, true);
        matrices(base);
        for (int mat = 0; mat < 5; mat++) {
            float k = mat == 0 ? .16f : mat == 3 ? .5f : .3f;
            GLES20.glUniform3f(uScale, k, k, k);
            use(texture(MAP_TEX[mat]));
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, mapStart[mat], mapLength[mat]);
        }
        use(white);

        bind(cubeVbo, false);
        spin += 2;
        float[] m = new float[16];
        for (Game.Loot l : game.loot) {
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, l.x, .55f, l.z);
            box(m, .08f, 1.6f, .08f, 0xffffd54a, 0, 1.1f, 0);
            Matrix.rotateM(m, 0, spin, 0, 1, 0);
            if (l.kind == Data.MED) medkit(m);
            else if (l.kind == Data.ARMOR) box(m, .6f, .65f, .25f, 0xff3fa9ff, 0, 0, 0);
            else gun(m, l.kind, -1);
        }
        for (Game.Wall w : game.walls) {
            World.Box b = w.box;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, (b.x0 + b.x1) / 2, 0, (b.z0 + b.z1) / 2);
            boolean skin = Data.patterned(w.skin);
            if (skin) use(texture("pat_" + w.skin));
            box(m, b.x1 - b.x0, b.y1, b.z1 - b.z0, skin ? 0xffffffff : 0xff9fe0ff, 0, b.y1 / 2, 0);
            use(white);
            box(m, b.x1 - b.x0 + .06f, .1f, b.z1 - b.z0 + .06f, 0xffffffff, 0, b.y1, 0);
        }
        for (Actor a : game.actors) {
            float[] s = smooth.get(a.id);
            if (s == null || Math.hypot(a.x - s[0], a.z - s[2]) > 4) smooth.put(a.id, s = new float[]{a.x, a.y, a.z, 0});
            float dx = (a.x - s[0]) * .35f, dz = (a.z - s[2]) * .35f;
            s[0] += dx; s[1] += (a.y - s[1]) * .35f; s[2] += dz;
            s[3] = Math.hypot(dx, dz) > .008 ? s[3] + .2f : 0;
            float facing = a.yaw;
            if (past != null) {
                int k = a.id * 5;
                if (past[k + 4] == 0 || a.id == cam.killer) continue;
                s = new float[]{past[k], past[k + 1], past[k + 2], 0};
                facing = past[k + 3];
            } else if (a.skinPet >= 0 && a.alive && !(dancing && a == self)) pet(m, a, s);
            if (past == null && (!a.alive || (!(dancing && a == self) && (a == self || a == eye)))) continue; // kamera ada di kepala eye
            boolean mate = game.mode != Data.BR && a.team == self.team;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, s[0], s[1], s[2]);
            Matrix.rotateM(m, 0, (float) Math.toDegrees(facing), 0, 1, 0);
            Matrix.scaleM(m, 0, a.scale, a.scale, a.scale);
            Emote.Pose pose = past == null && a.emote >= 0 && a.kind < 2 ? Emote.pose(Data.SKINS[a.emote].style, a.emoteTime) : null;
            if (pose != null) {
                Matrix.translateM(m, 0, pose.sway, pose.lift, 0);
                Matrix.rotateM(m, 0, (float) Math.toDegrees(pose.yaw), 0, 1, 0);
            }
            int[][] mesh = pose == null ? body(a, mate) : posed(a, mate, pose);
            float swing = a.crouch ? 0 : (float) Math.sin(s[3]) * 32;
            if (a.kind < 2 && game.cheats.get(Cheats.VIS, 7) && a.team != self.team) { // terlihat menembus tembok
                GLES20.glDisable(GLES20.GL_DEPTH_TEST);
                GLES20.glVertexAttrib3f(aColor, 0, 1, .4f);
                character(m, a, mesh, swing, false, pose);
                GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            }
            character(m, a, mesh, swing, true, pose);
            bind(cubeVbo, false);
            if (a.kind >= 2 || pose != null) continue;
            if (a.crouch) Matrix.translateM(m, 0, 0, -.42f, 0);
            Matrix.translateM(m, 0, .34f, 1.2f, -.4f);
            Matrix.rotateM(m, 0, (float) Math.toDegrees(a.pitch), 1, 0, 0);
            gun(m, a.gun(), a.gunSkin(a.gun()));
        }

        GLES20.glDisableVertexAttribArray(aNormal);
        GLES20.glVertexAttrib3f(aNormal, 0, 1, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glVertexAttrib3f(aColor, 1, .88f, .5f);
        GLES20.glUniform3f(uScale, 0, 0, 0);
        use(white);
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
            use(white);
            Matrix.setIdentityM(m, 0);
            Matrix.scaleM(m, 0, game.zoneR, 1, game.zoneR);
            matrices(m);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, zoneCount);
            GLES20.glUniform4f(uTint, 1, 1, 1, 1);
            GLES20.glDepthMask(true);
            GLES20.glDisable(GLES20.GL_BLEND);
        }

        effects();
        sprays();

        // senjata di tangan
        if (past == null && !dancing && eye.alive && !(self.alive && game.ads && Data.CLS[self.gun()] == Data.SNIPER)) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
            float[] keep = viewProj.clone();
            Matrix.perspectiveM(viewProj, 0, 70, (float) width / height, .05f, 10);
            GLES20.glUniform3f(uEye, 0, 0, 0);
            bind(cubeVbo, false);
            boolean reloading = game.reload > 0;
            Matrix.setIdentityM(m, 0);
            Matrix.translateM(m, 0, game.ads ? 0 : .24f, (game.ads ? -.16f : -.24f) - (reloading ? .18f : 0), -.42f + game.kick * .08f);
            Matrix.rotateM(m, 0, game.kick * 7 - (reloading ? 35 : 0), 1, 0, 0);
            gun(m, eye.gun(), eye.gunSkin(eye.gun()));
            System.arraycopy(keep, 0, viewProj, 0, 16);
        }
    }
}
