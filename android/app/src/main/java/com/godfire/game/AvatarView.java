package com.godfire.game;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Karakter 3D pemain di lobby, lengkap dengan skin yang dipakai. Geser untuk memutar. */
final class AvatarView extends View {
    private static final class Box { float x, y, z, w, h, d; int color; Bitmap skin; }
    private static final class Face { final float[] p = new float[8]; float depth, light; Box box; }
    private final List<Box> boxes = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final long born = System.currentTimeMillis();
    private float turn, lastX;

    AvatarView(Context c, int gunSkin, int charSkin) {
        super(c);
        Bitmap outfit = pattern(charSkin), metal = pattern(gunSkin);
        int shirt = outfit == null ? 0xff2f6fed : 0xffffffff, gun = metal == null ? 0xff3a404c : 0xffffffff;
        add(-.19f, .38f, 0, .3f, .76f, .32f, 0xff333a48, null);
        add(.19f, .38f, 0, .3f, .76f, .32f, 0xff333a48, null);
        add(-.19f, .06f, -.05f, .33f, .13f, .42f, 0xff16181e, null);
        add(.19f, .06f, -.05f, .33f, .13f, .42f, 0xff16181e, null);
        add(0, 1.11f, 0, .74f, .7f, .42f, shirt, outfit);
        add(0, .8f, 0, .77f, .1f, .45f, 0xff16181e, null);
        add(0, 1.68f, 0, .44f, .42f, .44f, 0xffe0ac7e, null);
        add(0, 1.93f, 0, .5f, .15f, .5f, shirt, outfit);
        add(-.1f, 1.72f, -.23f, .08f, .07f, .02f, 0xff16181e, null);
        add(.1f, 1.72f, -.23f, .08f, .07f, .02f, 0xff16181e, null);
        add(-.49f, 1.11f, 0, .2f, .68f, .24f, shirt, outfit);
        add(.49f, 1.22f, -.14f, .2f, .24f, .52f, shirt, outfit);
        add(.49f, 1.22f, -.45f, .17f, .2f, .14f, 0xffe0ac7e, null);
        // senjata di tangan kanan
        add(.49f, 1.33f, -.55f, .12f, .17f, .8f, gun, metal);
        add(.49f, 1.36f, -1.1f, .06f, .06f, .36f, 0xff14171c, null);
        add(.49f, 1.14f, -.68f, .08f, .24f, .12f, 0xff14171c, null);
        add(.49f, 1.47f, -.5f, .07f, .07f, .26f, 0xff14171c, null);
    }
    private Bitmap pattern(int skin) {
        if (skin < 0 || skin >= 13) return null;
        return BitmapFactory.decodeResource(getResources(), getResources().getIdentifier("pat_" + skin, "drawable", getContext().getPackageName()));
    }
    private void add(float x, float y, float z, float w, float h, float d, int color, Bitmap skin) {
        Box b = new Box(); b.x = x; b.y = y; b.z = z; b.w = w; b.h = h; b.d = d; b.color = color; b.skin = skin; boxes.add(b);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) turn += (e.getX() - lastX) * .012f;
        lastX = e.getX();
        return true;
    }
    @Override protected void onDraw(Canvas c) {
        float scale = getHeight() / 2.55f, cx = getWidth() / 2f, floor = getHeight() * .9f;
        float yaw = (float) Math.PI - .55f + turn + (float) Math.sin((System.currentTimeMillis() - born) / 1400.0) * .25f;
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        paint.setShader(new RadialGradient(cx, floor, scale * .9f, new int[]{0xccffa022, 0x44ff5a00, 0}, null, Shader.TileMode.CLAMP));
        paint.setColorFilter(null);
        c.save(); c.scale(1, .28f, cx, floor); c.drawCircle(cx, floor, scale * .9f, paint); c.restore();
        paint.setShader(null);

        List<Face> faces = new ArrayList<>();
        int[][] sides = {{0, 1, 3, 2, 0, 0, -1}, {4, 5, 7, 6, 0, 0, 1}, {0, 2, 6, 4, -1, 0, 0}, {1, 3, 7, 5, 1, 0, 0}, {2, 3, 7, 6, 0, 1, 0}};
        float breathe = (float) Math.sin((System.currentTimeMillis() - born) / 500.0) * .008f;
        for (Box b : boxes) {
            for (int[] s : sides) {
                float nx = s[4] * cos + s[6] * sin, nz = -s[4] * sin + s[6] * cos;
                if (s[5] == 0 && nz >= 0) continue; // sisi belakang tidak terlihat
                Face f = new Face(); f.box = b;
                f.light = .7f + .3f * Math.max(0, -nz * .8f - nx * .5f) + (s[5] == 1 ? .25f : 0);
                for (int k = 0; k < 4; k++) {
                    int v = s[k == 2 ? 2 : k == 3 ? 3 : k];
                    float x = b.x + ((v & 1) - .5f) * b.w, y = b.y + (((v >> 1) & 1) - .5f) * b.h, z = b.z + (((v >> 2) & 1) - .5f) * b.d;
                    if (b.y > .7f) y += breathe;
                    float rx = x * cos + z * sin, rz = -x * sin + z * cos;
                    float persp = 6f / (6f + rz);
                    f.p[k * 2] = cx + rx * scale * persp;
                    f.p[k * 2 + 1] = floor - ((y - 1.1f) * persp + 1.1f - rz * .12f) * scale;
                    f.depth += rz / 4;
                }
                faces.add(f);
            }
        }
        faces.sort((a, b) -> Float.compare(b.depth, a.depth));
        Path path = new Path();
        RectF bounds = new RectF();
        Matrix m = new Matrix();
        for (Face f : faces) {
            path.reset();
            path.moveTo(f.p[0], f.p[1]);
            for (int k = 1; k < 4; k++) path.lineTo(f.p[k * 2], f.p[k * 2 + 1]);
            path.close();
            int l = Math.min(255, (int) (f.light * 255));
            int color = f.box.color;
            if (f.box.skin != null) {
                path.computeBounds(bounds, false);
                BitmapShader shader = new BitmapShader(f.box.skin, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
                m.setScale(scale * .8f / f.box.skin.getWidth(), scale * .8f / f.box.skin.getHeight());
                m.postTranslate(bounds.left, bounds.top);
                shader.setLocalMatrix(m);
                paint.setShader(shader);
                paint.setColorFilter(new LightingColorFilter(Color.rgb(l, l, l), 0));
                paint.setColor(Color.WHITE);
            } else {
                paint.setShader(null);
                paint.setColorFilter(null);
                paint.setColor(Color.rgb(Color.red(color) * l / 255, Color.green(color) * l / 255, Color.blue(color) * l / 255));
            }
            c.drawPath(path, paint);
        }
        postInvalidateDelayed(33);
    }
}
