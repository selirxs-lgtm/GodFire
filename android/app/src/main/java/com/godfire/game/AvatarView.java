package com.godfire.game;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Karakter 3D pemain di lobby, lengkap dengan skin yang dipakai. Geser untuk memutar. */
final class AvatarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final long born = System.currentTimeMillis();
    private float turn, lastX, downX;
    private long emoteStart;
    private int emote = -1, next;
    /** Emot yang dimainkan saat karakter diketuk. */
    int[] emotes = Data.freeEmotes();
    private int[] look = Data.emptyLook();
    private int charSkin = -1;
    private boolean loop, held;
    /** 0 seluruh badan, 1 kepala, 2 kaki, 3 punggung, 4 tangan. */
    private int focus;

    private static final int TEX = 128;
    private final boolean still;
    private final int gunSkin;
    private Body.Model body;
    private Body.Mesh gun;
    private final Body.Mesh pet = new Body.Mesh();
    private int[] outfit, metal;
    private Raster raster;
    private Bitmap frame;

    /** still = kartu koleksi: tanpa senjata, tidak berputar. */
    AvatarView(Context c, int gunSkin, int charSkin, boolean still) {
        super(c);
        this.still = still; this.gunSkin = gunSkin;
        wear(charSkin);
    }
    /** Pet di samping karakter; alone = hanya pet (kartu koleksi). */
    void pet(int skin, boolean alone) {
        if (skin < 0) return;
        if (alone) { body = null; gun = null; }
        pet.size = 0;
        float k = alone ? 2.4f : .75f, side = alone ? 0 : -.85f;
        for (float[] b : Pets.boxes(skin))
            Body.box(pet, Pets.color(b), side + b[0] * k, b[1] * k + (alone ? .4f : Pets.flies(skin) ? 1.2f : 0), b[2] * k - (alone ? 0 : .3f),
                    b[3] * k * .55f, b[4] * k * .55f, b[5] * k * .55f);
        invalidate();
    }
    void wear(int charSkin) {
        this.charSkin = charSkin;
        outfit = pattern(charSkin); metal = still ? null : pattern(gunSkin);
        body = Body.build(style());
        gun = null;
        if (!still) {
            gun = new Body.Mesh();
            int main = metal == null ? 0x454c5a : 0xffffff, black = 0x14171c;
            Body.box(gun, main, .34f, 1.2f, -.62f, .055f, .085f, .36f);
            Body.box(gun, main, .34f, 1.18f, -.2f, .045f, .07f, .12f); // popor
            Body.box(gun, black, .34f, 1.23f, -1.12f, .028f, .028f, .2f);
            Body.box(gun, black, .34f, 1.02f, -.74f, .035f, .12f, .055f); // magasin
            Body.box(gun, black, .34f, 1.07f, -.45f, .032f, .085f, .045f);
            Body.box(gun, black, .34f, 1.32f, -.58f, .028f, .035f, .11f); // bidikan
        }
        invalidate();
    }
    void wear(int charSkin, int[] parts) { look = parts.clone(); wear(charSkin); }
    void focus(int where) { focus = where; invalidate(); }
    /** Peragakan emot terus-menerus (pratinjau); di kartu koleksi ditampilkan diam. */
    void show(int emoteSkin) { emote = emoteSkin; loop = true; emoteStart = System.currentTimeMillis(); invalidate(); }
    /** Satu pose emot yang diam, untuk kartu koleksi. */
    void hold(int emoteSkin) { emote = emoteSkin; held = true; invalidate(); }
    private Body.Style style() {
        Body.Style s = Body.style(charSkin, look);
        s.armsDown = still;
        return s;
    }
    private int[] pattern(int skin) {
        if (!Data.patterned(skin)) return null;
        Bitmap b = Bitmap.createScaledBitmap(Art.get("pat_" + skin), TEX, TEX, true);
        int[] px = new int[TEX * TEX];
        b.getPixels(px, 0, TEX, 0, 0, TEX, TEX);
        return px;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (still) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) downX = e.getX();
        if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getX() - downX) < 20) { // ketuk = emote
            emote = emotes[next++ % emotes.length]; emoteStart = System.currentTimeMillis();
        }
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) turn += (e.getX() - lastX) * .012f;
        lastX = e.getX();
        return true;
    }
    @Override protected void onDraw(Canvas c) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float scale = getHeight() / 2.55f, cx = getWidth() / 2f, floor = getHeight() * .9f;
        if (focus == 1) { scale = getHeight() / .85f; floor = getHeight() * .5f + 1.73f * scale; }
        else if (focus == 2) { scale = getHeight() / 1.15f; floor = getHeight() * .5f + .45f * scale; }
        else if (focus == 4) { scale = getHeight() / 1.2f; floor = getHeight() * .5f + 1f * scale; }
        long now = System.currentTimeMillis();
        float yaw = -.5f + turn + (focus == 3 ? 3.1f : still ? .1f : (float) Math.sin((now - born) / 1400.0) * .25f);
        float t = (now - emoteStart) / 1000f, twirl = 0;
        Emote.Pose pose = null;
        boolean playing = emote >= 0 && (held || loop || (emoteStart > 0 && t < Game.EMOTE_TIME));
        if (playing) pose = Emote.pose(Data.SKINS[emote].style, held ? .45f : t);
        else if (!still && (now - born) % 6000 > 4800) twirl = ((now - born) % 6000 - 4800) / 1200f * (float) Math.PI * 4;
        Body.Model model = body;
        if (pose != null && body != null) {
            Body.Style st = style();
            st.pose = pose;
            model = Body.build(st);
            yaw += pose.yaw;
        }
        float hop = pose == null ? 0 : pose.lift, sway = pose == null ? 0 : pose.sway, lean = pose == null ? 0 : pose.lean;
        float legs = pose != null && pose.flip ? lean : 0;

        paint.setShader(new RadialGradient(cx, floor, scale * .9f, new int[]{0xccffa022, 0x44ff5a00, 0}, null, Shader.TileMode.CLAMP));
        c.save(); c.scale(1, .28f, cx, floor); c.drawCircle(cx, floor, scale * .9f, paint); c.restore();
        paint.setShader(null);

        // digambar di resolusi terbatas supaya tetap ringan
        float k = Math.min(1, 640f / getHeight());
        int w = Math.max(1, (int) (getWidth() * k)), h = Math.max(1, (int) (getHeight() * k));
        if (raster == null || raster.width != w || raster.height != h) {
            raster = new Raster(w, h);
            frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        raster.clear();
        float breathe = (float) Math.sin((now - born) / 500.0) * .008f, s = scale * k, mx = cx * k, my = floor * k;
        if (model != null) {
            raster.mesh(model.legL, yaw, hop, sway * .3f, s, mx, my, null, 0, legs + (pose == null ? 0 : pose.legL), Body.HIP, 0);
            raster.mesh(model.legR, yaw, hop, sway * .3f, s, mx, my, null, 0, legs + (pose == null ? 0 : pose.legR), Body.HIP, 0);
            raster.mesh(model.upper, yaw, hop + breathe, sway, s, mx, my, null, 0, lean, Body.HIP, 0);
            raster.mesh(model.cloth, yaw, hop + breathe, sway, s, mx, my, outfit, TEX, lean, Body.HIP, 0);
        }
        if (gun != null && pose == null) raster.mesh(gun, yaw, hop + breathe, sway, s, mx, my, metal, TEX, twirl, 1.2f, -.5f);
        raster.mesh(pet, yaw, 0, 0, s, mx, my, null, 0);
        frame.setPixels(raster.pixels, 0, w, 0, 0, w, h);
        c.drawBitmap(frame, null, new RectF(0, 0, getWidth(), getHeight()), paint);
        if (!still || loop) postInvalidateDelayed(33);
    }
}
