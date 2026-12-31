package com.godfire.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.opengl.Matrix;
import android.view.MotionEvent;
import android.view.View;
import java.util.HashMap;
import java.util.Map;

/** Tombol sentuh dan informasi di atas layar 3D. */
final class Hud extends View {
    private final Game game;
    private final Renderer3D renderer;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean invert;
    private final int cross;
    private final Runnable onQuit;
    private final Map<Integer, Touch> touches = new HashMap<>();
    private final Map<String, Bitmap> images = new HashMap<>();
    private Bitmap image(String name) {
        Bitmap b = images.get(name);
        if (b == null) images.put(name, b = Art.get(name));
        return b;
    }
    private int shopTab = 2;
    /** Petunjuk untuk pertandingan pertama. */
    boolean tutorial;
    private final SharedPreferences prefs;
    private float alpha = 1;
    private float u = 1, knobX, knobY, stickX, stickY;
    private boolean stickOn;

    private static final class Touch { float x, y, sx, sy; String type; Touch(float x, float y, String t) { this.x = sx = x; this.y = sy = y; type = t; } }

    Hud(Context c, Game game, Renderer3D renderer, boolean invert, int cross, Runnable onQuit, SharedPreferences prefs) {
        super(c);
        this.prefs = prefs; alpha = prefs.getFloat("hud_alpha", 1);
        this.game = game; this.renderer = renderer; this.invert = invert; this.cross = cross; this.onQuit = onQuit;
    }

    /** Tombol toko tetap; tombol lain mengikuti letak pilihan pemain. */
    private RectF rect(String id) {
        float w = getWidth() / u;
        if (id.startsWith("buy")) {
            int k = Integer.parseInt(id.substring(3));
            return r(w / 2 - 242 + (k % 5) * 97, 140 + (k / 5) * 68, 93, 64);
        }
        if (id.startsWith("tab")) return r(w / 2 - 242 + (id.charAt(3) - '0') * 97, 108, 93, 26);
        RectF b = HudLayout.get(prefs, id, w);
        return r(b.left, b.top, b.width(), b.height());
    }
    private RectF r(float x, float y, float w, float h) { return new RectF(x * u, y * u, (x + w) * u, (y + h) * u); }

    private boolean chatOpen;
    private boolean emoteOpen;
    /** Emot milik pemain, diisi MainActivity. */
    int[] emotes = Data.freeEmotes();
    private RectF chatRect(int k) {
        RectF b = rect("chat");
        float w = 132 * u, h = 30 * u, step = 34 * u, col = w + 4 * u;
        int rows = (Game.CHATS.length + 1) / 2;
        float x = b.right + 6 * u + col * 2 > getWidth() ? b.left - 6 * u - col * 2 : b.right + 6 * u;
        float y = Math.max(0, Math.min(b.top, getHeight() - step * rows));
        x += (k / rows) * col;
        y += (k % rows) * step;
        return new RectF(x, y, x + w, y + h);
    }
    private String hit(float x, float y) {
        if (!game.self.alive) return rect("quit").contains(x, y) ? "quit" : "watch";
        if (emoteOpen) for (int n = 0; n < emotes.length; n++) {
            RectF r = emoteRect(n);
            Data.Skin e = Data.SKINS[emotes[n]];
            fill(c, r, 0xee141a2c, 10);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * u); p.setColor(e.color);
            c.drawRoundRect(r, 10 * u, 10 * u, p);
            text(c, e.name, r.centerX(), r.centerY() + 4 * u, 12, Color.WHITE, Paint.Align.CENTER);
        }
        if (chatOpen) for (int k = 0; k < Game.CHATS.length; k++) if (chatRect(k).contains(x, y)) return "say" + k;
        if (game.phase == Game.BUY && game.self.alive)
            {
            for (int k = 0; k < Data.SHOP_TABS.length; k++) if (rect("tab" + k).contains(x, y)) return "tab" + k;
            for (int k = 0; k < Data.shop(shopTab).length; k++) if (rect("buy" + k).contains(x, y)) return "buy" + k;
        }
        if (emoteOpen) for (int k = 0; k < emotes.length; k++) if (emoteRect(k).contains(x, y)) return "emo" + k;
        for (String id : HudLayout.IDS) {
            if (id.equals("pick") && game.nearLoot() == null) continue;
            if (rect(id).contains(x, y)) return id;
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        boolean quit = false;
        synchronized (game) {
            int action = e.getActionMasked(), index = e.getActionIndex(), pid = e.getPointerId(index);
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                float x = e.getX(index), y = e.getY(index);
                String id = hit(x, y);
                Touch t = new Touch(x, y, "btn");
                if ("watch".equals(id)) { if (game.killcam != null) game.killcam = null; else game.nextViewer(); }
                else if (id == null) {
                    if (x < getWidth() * .4f) { t.type = "move"; stickOn = true; stickX = x; stickY = y; }
                    else t.type = "look";
                } else if (id.startsWith("fire")) { t.type = "fire"; game.fire = true; game.aiming = true; }
                else if (id.equals("crouch")) game.toggleCrouch();
                else if (id.equals("jump")) game.jump = true;
                else if (id.equals("ads")) game.ads = !game.ads;
                else if (id.equals("reload")) game.startReload();
                else if (id.equals("med")) game.useMed();
                else if (id.equals("pick")) game.pickup();
                else if (id.startsWith("slot")) game.swap(id.charAt(4) - '0');
                else if (id.equals("quit")) quit = true;
                else if (id.startsWith("tab")) shopTab = id.charAt(3) - '0';
                else if (id.equals("gloo")) game.gloo();
                else if (id.equals("skill")) game.useSkill();
                else if (id.equals("spray")) game.spray();
                else if (id.equals("chat")) { chatOpen = !chatOpen; emoteOpen = false; }
                else if (id.equals("emote")) { emoteOpen = !emoteOpen; chatOpen = false; }
                else if (id.startsWith("emo")) { game.emote(emotes[Integer.parseInt(id.substring(3))]); emoteOpen = false; }
                else if (id.startsWith("say")) { game.quickChat(Integer.parseInt(id.substring(3))); chatOpen = false; }
                else if (id.startsWith("buy")) game.requestBuy(Data.shop(shopTab)[id.charAt(3) - '0']);
                touches.put(pid, t);
            } else if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    Touch t = touches.get(e.getPointerId(i));
                    if (t == null) continue;
                    float x = e.getX(i), y = e.getY(i), dx = x - t.x, dy = y - t.y;
                    t.x = x; t.y = y;
                    if (t.type.equals("move")) {
                        float ox = x - t.sx, oy = y - t.sy, len = (float) Math.hypot(ox, oy), max = 50 * u;
                        if (len > max) { ox *= max / len; oy *= max / len; }
                        knobX = ox; knobY = oy; game.moveX = ox / max; game.moveY = -oy / max;
                    } else if (!t.type.equals("btn")) game.look(dx / u, dy / u, invert);
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                release(touches.remove(pid));
            } else if (action == MotionEvent.ACTION_CANCEL) {
                for (Touch t : touches.values()) release(t);
                touches.clear();
            }
        }
        if (quit) onQuit.run();
        return true;
    }
    private void release(Touch t) {
        if (t == null) return;
        if (t.type.equals("fire")) game.fire = game.aiming = false;
        if (t.type.equals("move")) { game.moveX = game.moveY = 0; knobX = knobY = 0; stickOn = false; }
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
        p.setStyle(Paint.Style.FILL); p.setTextSize(size * u); p.setTextAlign(align); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setShadowLayer(3 * u, 0, u, 0xff000000);
        p.setColor(color);
        c.drawText(s, x, y, p);
        p.clearShadowLayer();
    }
    private void fill(Canvas c, RectF r, int color, float round) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawRoundRect(r, round * u, round * u, p); }
    private void button(Canvas c, String id, String label, boolean on, int color, float round) {
        RectF r = rect(id);
        int fillColor = on ? 0xbb965a00 : color;
        fill(c, r, (fillColor & 0xffffff) | (int) ((fillColor >>> 24) * alpha) << 24, round);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(on ? 0xffffb000 : 0x66ffffff);
        c.drawRoundRect(r, round * u, round * u, p);
        text(c, label, r.centerX(), r.centerY() + 5 * u, 13, Color.WHITE, Paint.Align.CENTER);
    }

    @Override protected void onDraw(Canvas c) {
        u = getHeight() / 390f;
        synchronized (game) { paint(c); }
        postInvalidateDelayed(16);
    }
    private final float[] world4 = new float[4], screen = new float[4];
    /** Titik dunia ke layar; false kalau di belakang kamera. */
    private float[] project(float x, float y, float z) {
        world4[0] = x; world4[1] = y; world4[2] = z; world4[3] = 1;
        Matrix.multiplyMV(screen, 0, renderer.viewProj, 0, world4, 0);
        if (screen[3] <= .1f) return null;
        return new float[]{(screen[0] / screen[3] + 1) * getWidth() / 2f, (1 - screen[1] / screen[3]) * getHeight() / 2f};
    }
    private void esp(Canvas c, Actor s) {
        Cheats k = game.cheats;
        if (k.get(Cheats.VIS, 5)) for (Game.Loot l : game.loot) {
            float[] at = project(l.x, .8f, l.z);
            if (at != null) text(c, Data.NAME[l.kind], at[0], at[1], 9, 0xffffd54a, Paint.Align.CENTER);
        }
        for (Actor a : game.actors) {
            if (!a.alive || a == s || a.team == s.team) continue;
            float[] feet = project(a.x, a.y, a.z), top = project(a.x, a.y + (a.crouch ? 1.45f : 2.05f), a.z);
            if (feet == null || top == null) continue;
            float h = Math.max(4 * u, feet[1] - top[1]), half = h * .26f, x = top[0];
            if (k.get(Cheats.VIS, 4)) { p.setStrokeWidth(u); p.setColor(0xaaff4040); c.drawLine(getWidth() / 2f, 0, x, top[1], p); }
            if (k.get(Cheats.VIS, 0)) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * u); p.setColor(0xffff3030);
                c.drawRect(x - half, top[1], x + half, feet[1], p);
                p.setStyle(Paint.Style.FILL);
            }
            if (k.get(Cheats.VIS, 3)) {
                fill(c, new RectF(x - half - 6 * u, top[1], x - half - 2 * u, feet[1]), 0x99000000, 1);
                fill(c, new RectF(x - half - 6 * u, feet[1] - h * Math.max(0, Math.min(1, a.hp / a.maxHp)), x - half - 2 * u, feet[1]), 0xff4cd964, 1);
            }
            if (k.get(Cheats.VIS, 1)) text(c, a.name, x, top[1] - 4 * u, 10, Color.WHITE, Paint.Align.CENTER);
            if (k.get(Cheats.VIS, Cheats.ENEMY_GUN)) text(c, Data.NAME[a.gun()], x, feet[1] + 23 * u, 9, 0xff8fd0ff, Paint.Align.CENTER);
            if (k.get(Cheats.VIS, Cheats.HP_TEXT)) text(c, (int) Math.ceil(a.hp) + " HP", x + half + 16 * u, top[1] + 10 * u, 10, 0xff4cd964, Paint.Align.CENTER);
            if (k.get(Cheats.VIS, Cheats.SKELETON)) skeleton(c, a);
            if (k.get(Cheats.VIS, 2)) text(c, (int) Math.hypot(a.x - s.x, a.z - s.z) + " m", x, feet[1] + 12 * u, 10, 0xffffd54a, Paint.Align.CENTER);
        }
    }
    /** Garis tulang: pasangan titik (samping, tinggi) relatif terhadap musuh. */
    private static final float[][] BONES = {
        {0, 1.62f, 0, .92f}, {0, 1.38f, -.34f, 1.18f}, {-.34f, 1.18f, -.4f, .86f}, {0, 1.38f, .34f, 1.18f}, {.34f, 1.18f, .4f, .86f},
        {0, .92f, -.18f, .48f}, {-.18f, .48f, -.2f, .03f}, {0, .92f, .18f, .48f}, {.18f, .48f, .2f, .03f}};
    private void skeleton(Canvas c, Actor a) {
        float sx = (float) Math.cos(game.self.yaw), sz = -(float) Math.sin(game.self.yaw), k = a.scale, low = a.crouch ? .7f : 1;
        p.setStrokeWidth(1.3f * u); p.setColor(0xffffffff);
        for (float[] b : BONES) {
            float[] from = project(a.x + sx * b[0] * k, a.y + b[1] * low * k, a.z + sz * b[0] * k);
            if (from == null) continue;
            float x = from[0], y = from[1];
            float[] to = project(a.x + sx * b[2] * k, a.y + b[3] * low * k, a.z + sz * b[2] * k);
            if (to != null) c.drawLine(x, y, to[0], to[1], p);
        }
    }
    private void cheatOverlay(Canvas c, Actor s) {
        Cheats k = game.cheats;
        float W = getWidth(), H = getHeight(), cx = W / 2, cy = H / 2;
        if (!s.alive) return;
        int alive = 0;
        float nearest = 1e9f;
        for (Actor a : game.actors) {
            if (!a.alive || a == s || a.team == s.team) continue;
            alive++;
            float dx = a.x - s.x, dz = a.z - s.z, d = (float) Math.hypot(dx, dz);
            nearest = Math.min(nearest, d);
            if (!k.get(Cheats.VIS, Cheats.ARROWS)) continue;
            double turn = Math.atan2(-dx, -dz) - s.yaw;
            if (Math.cos(turn) > .75) continue; // sudah terlihat di layar
            float ax = cx - (float) Math.sin(turn) * 130 * u, ay = cy - (float) Math.cos(turn) * 130 * u;
            c.save(); c.rotate((float) -Math.toDegrees(turn), ax, ay);
            Path arrow = new Path();
            arrow.moveTo(ax, ay - 9 * u); arrow.lineTo(ax + 7 * u, ay + 5 * u); arrow.lineTo(ax - 7 * u, ay + 5 * u); arrow.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xddff3b3b); c.drawPath(arrow, p);
            c.restore();
        }
        if (k.get(Cheats.VIS, Cheats.COUNT)) text(c, "MUSUH HIDUP: " + alive, cx, 62 * u, 12, 0xffff8080, Paint.Align.CENTER);
        if (k.get(Cheats.VIS, Cheats.NEAR) && nearest < 14) text(c, "⚠ MUSUH DEKAT " + (int) nearest + " m", cx, 80 * u, 14, 0xffff3030, Paint.Align.CENTER);
        if (k.get(Cheats.VIS, Cheats.AIM_LINE)) {
            Actor t = game.silentTarget() != null ? game.silentTarget() : game.locked();
            if (t != null) {
                float[] z = Game.zonePoint(t, k.zone), at = project(z[0], z[1], z[2]);
                if (at != null) {
                    p.setStrokeWidth(1.5f * u); p.setColor(0xff00e5ff); c.drawLine(cx, cy, at[0], at[1], p);
                    p.setStyle(Paint.Style.FILL); c.drawCircle(at[0], at[1], 4 * u, p);
                }
            }
        }
    }
    /** Kisi emot di tengah layar, empat kolom. */
    private RectF emoteRect(int k) {
        float w = 108 * u, h = 40 * u, gap = 6 * u;
        int cols = 4, rows = (emotes.length + cols - 1) / cols;
        float x = getWidth() / 2f - (cols * w + (cols - 1) * gap) / 2 + (k % cols) * (w + gap);
        float y = getHeight() / 2f - (rows * h + (rows - 1) * gap) / 2 + (k / cols) * (h + gap);
        return new RectF(x, y, x + w, y + h);
    }
    private void rain(Canvas c, float W, float H) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0x55aaccff);
        float t = (System.currentTimeMillis() % 100000) / 1000f;
        for (int i = 0; i < 90; i++) {
            float x = (i * 137.5f * u) % W, y = ((i * 91.7f + t * (520 + i % 7 * 40)) % 420 - 20) * u;
            c.drawLine(x, y, x - 3 * u, y + 16 * u, p);
        }
    }
    private void paint(Canvas c) {
        float W = getWidth(), H = getHeight(), cx = W / 2, cy = H / 2;
        Actor s = game.self;
        int g = s.gun();
        boolean scoped = game.ads && Data.CLS[g] == Data.SNIPER && s.alive;
        if (game.weather == 2) rain(c, W, H);
        if (scoped) {
            Path ring = new Path();
            ring.setFillType(Path.FillType.EVEN_ODD);
            ring.addRect(0, 0, W, H, Path.Direction.CW); ring.addCircle(cx, cy, H * .37f, Path.Direction.CW);
            p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); c.drawPath(ring, p);
            c.drawRect(0, cy - u / 2, W, cy + u / 2, p); c.drawRect(cx - u / 2, 0, cx + u / 2, H, p);
        }
        if (game.hurt > 0) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(50 * u); p.setColor(Color.argb((int) (game.hurt * 200), 200, 0, 0));
            c.drawRect(0, 0, W, H, p);
            p.setStrokeWidth(7 * u); p.setColor(0xffff3030);
            c.drawArc(cx - 95 * u, cy - 95 * u, cx + 95 * u, cy + 95 * u, (float) Math.toDegrees(-game.hurtAngle) - 120, 60, false, p);
        }
        // nama teman satu tim
        if (game.mode != Data.BR) {
            float[] v = new float[4];
            for (Actor a : game.actors) {
                if (!a.alive || a == s || a.team != s.team) continue;
                Matrix.multiplyMV(v, 0, renderer.viewProj, 0, new float[]{a.x, a.y + 2.3f, a.z, 1}, 0);
                if (v[3] <= .1f) continue;
                text(c, a.name, (v[0] / v[3] + 1) * cx, (1 - v[1] / v[3]) * cy, 10, 0xff8fd0ff, Paint.Align.CENTER);
            }
        }
        esp(c, s);
        for (Game.Pop d : game.pops) {
            float[] at = project(d.x, d.y, d.z);
            if (at == null) continue;
            float age = Game.POP_LIFE - d.life, x = at[0] + d.side * 18 * u, y = at[1] - age * 38 * u;
            int alpha = (int) (255 * Math.min(1, d.life * 3));
            float size = d.head ? 22 : 16;
            String n = "-" + Math.max(1, Math.round(d.amount));
            text(c, n, x + u, y + u, size, alpha << 24, Paint.Align.CENTER);
            text(c, n, x, y, size, alpha << 24 | (d.head ? 0xff4040 : 0xffe066), Paint.Align.CENTER);
        }
        cheatOverlay(c, s);
        if (!scoped && s.alive && s.emote < 0) {
            if (game.locked() != null) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * u); p.setColor(0xccff3030); c.drawCircle(cx, cy, 14 * u, p);
            }
            if (cross < 0) text(c, "+", cx, cy + 10 * u, 28, game.locked() != null ? 0xffff5050 : Color.WHITE, Paint.Align.CENTER);
            else c.drawBitmap(image("xh_" + cross), null, new RectF(cx - 17 * u, cy - 17 * u, cx + 17 * u, cy + 17 * u), p);
        }
        if (game.hitMark > 0) text(c, "✕", cx, cy + 15 * u, 40, game.headHit ? 0xffff4040 : Color.WHITE, Paint.Align.CENTER);

        // peta kecil
        float ms = 124 * u, mx = 8 * u, k = ms / (game.world.size * 2), size = game.world.size;
        fill(c, new RectF(mx, mx, mx + ms, mx + ms), 0x77000000, 8);
        p.setColor(0x55ffffff);
        for (World.Box b : game.world.boxes) if (b.y0 == 0 && b.y1 > 2)
            c.drawRect(mx + Math.max(0, b.x0 + size) * k, mx + Math.max(0, b.z0 + size) * k, mx + Math.min(size * 2, b.x1 + size) * k, mx + Math.min(size * 2, b.z1 + size) * k, p);
        if (game.mode == Data.BR) {
            c.save(); c.clipRect(mx, mx, mx + ms, mx + ms);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * u); p.setColor(0xffff7a2f);
            c.drawCircle(mx + size * k, mx + size * k, game.zoneR * k, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        if (game.cheats.get(Cheats.VIS, 6)) for (Actor a : game.actors) {
            if (!a.alive || a == s || a.team == s.team) continue;
            p.setColor(0xffff3030); c.drawCircle(mx + (a.x + size) * k, mx + (a.z + size) * k, 2.5f * u, p);
        }
        for (Actor a : game.actors) {
            if (!a.alive || a == s || game.mode != Data.TDM || a.team != s.team) continue;
            p.setColor(0xff4aa8ff); c.drawCircle(mx + (a.x + size) * k, mx + (a.z + size) * k, 2.5f * u, p);
        }
        c.save();
        c.translate(mx + (s.x + size) * k, mx + (s.z + size) * k);
        c.rotate((float) Math.toDegrees(-s.yaw));
        Path arrow = new Path(); arrow.moveTo(0, -6 * u); arrow.lineTo(4 * u, 4 * u); arrow.lineTo(-4 * u, 4 * u); arrow.close();
        p.setStyle(Paint.Style.FILL); p.setColor(0xffffd54a); c.drawPath(arrow, p);
        c.restore();

        // info atas
        int left = (int) Math.max(0, game.mode != Data.BR ? game.phaseTime : Game.BR_TIME - game.time);
        String clock = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
        for (Actor boss : game.actors) {
            if (!boss.alive || (boss.kind != 1 && boss.kind != 3)) continue;
            text(c, boss.name.toUpperCase(), cx, 56 * u, 12, 0xffff6b6b, Paint.Align.CENTER);
            fill(c, new RectF(cx - 120 * u, 60 * u, cx + 120 * u, 68 * u), 0x99000000, 3);
            fill(c, new RectF(cx - 120 * u, 60 * u, cx - 120 * u + 240 * u * Math.max(0, Math.min(1, boss.hp / boss.maxHp)), 68 * u), 0xffe53935, 3);
        }
        if (game.mode == Data.ZOMBIE) {
            int left2 = 0, mates = 0;
            for (Actor a : game.actors) if (a.alive) { if (a.team == s.team) mates++; else left2++; }
            text(c, "Gelombang " + game.round + "/" + Data.WAVES + "  " + clock, cx, 21 * u, 14, Color.WHITE, Paint.Align.CENTER);
            text(c, mates + " penyintas  ·  " + left2 + " zombie", cx, 38 * u, 11, 0xff9cff8a, Paint.Align.CENTER);
        } else if (game.mode != Data.BR) {
            if (!game.training) text(c, String.valueOf(game.score[s.team]), cx - 90 * u, 24 * u, 22, 0xff6db8ff, Paint.Align.CENTER);
            if (!game.training) text(c, String.valueOf(game.score[1 - s.team]), cx + 90 * u, 24 * u, 22, 0xffff6b6b, Paint.Align.CENTER);
            if (game.training) text(c, "LATIHAN  ·  target 8 - 35 m", cx, 21 * u, 14, Color.WHITE, Paint.Align.CENTER); else
            text(c, "Ronde " + game.round + "  " + clock, cx, 21 * u, 14, Color.WHITE, Paint.Align.CENTER);
            int mine = 0, theirs = 0;
            for (Actor a : game.actors) if (a.alive) { if (a.team == s.team) mine++; else theirs++; }
            if (!game.training)
            text(c, mine + " hidup  vs  " + theirs + " hidup  ·  menang " + Data.winRounds(game.mode) + " ronde", cx, 38 * u, 11, Color.WHITE, Paint.Align.CENTER);
        } else {
            int alive = 0; for (Actor a : game.actors) if (a.alive) alive++;
            text(c, "Sisa " + alive + "  ·  Kill " + s.kills + "  ·  " + clock, cx, 21 * u, 14, Color.WHITE, Paint.Align.CENTER);
            if (s.alive && Math.hypot(s.x, s.z) > game.zoneR) text(c, "MASUK ZONA!", cx, 40 * u, 16, 0xffff6b6b, Paint.Align.CENTER);
        }
        if (tutorial && s.alive && game.phase == Game.PLAY && game.time < 45) {
            String[] tips = {"Geser KIRI layar untuk jalan, KANAN untuk melihat", "Tahan TEMBAK lalu geser ke atas untuk bidik kepala",
                    "Ditembak? Tekan GLOO untuk pasang dinding", "Tombol bisa dipindah di Pengaturan > Atur HUD"};
            text(c, tips[((int) game.time / 8) % tips.length], cx, H * .24f, 14, 0xff9fe8ff, Paint.Align.CENTER);
        }
        float fy = 50 * u;
        for (String line : game.feed) { text(c, line, W - 10 * u, fy, 11, Color.WHITE, Paint.Align.RIGHT); fy += 15 * u; }
        if (game.toastTime > 0) text(c, game.toast, cx, H * .3f, 15, 0xffffd54a, Paint.Align.CENTER);
        float chatY = 144 * u;
        for (Game.Chat line : game.chats) { text(c, line.text, 90 * u, chatY, 11, 0xff9fe8ff, Paint.Align.LEFT); chatY += 15 * u; }
        if (s.alive) for (Game.Ping ping : game.pings) {
            float[] at = project(ping.x, ping.y + 1.2f, ping.z);
            if (at == null) continue;
            int color = ping.type == 0 ? 0xffff5252 : ping.type == 1 ? 0xffffd54a : 0xff55e0ff;
            text(c, "\u25bc", at[0], at[1], 18, color, Paint.Align.CENTER);
            text(c, (int) Math.hypot(ping.x - s.x, ping.z - s.z) + " m", at[0], at[1] - 18 * u, 10, color, Paint.Align.CENTER);
        }

        if (!s.alive) {
            // sudah gugur: tombol disembunyikan, tinggal menonton
            Actor v = game.viewer();
            button(c, "quit", "✕", false, 0x77141822, 8);
            Game.Killcam cam = game.killcam;
            if (cam != null) {
                Actor shooter = game.actors.get(cam.killer);
                fill(c, new RectF(0, H - 86 * u, W, H), 0x99000000, 0);
                text(c, "KILLCAM", cx, H - 62 * u, 20, 0xffff6b6b, Paint.Align.CENTER);
                text(c, "Ditembak " + shooter.name + " dari " + (int) Math.hypot(shooter.x - s.x, shooter.z - s.z) + " m  ·  ketuk untuk lewati", cx, H - 38 * u, 13, Color.WHITE, Paint.Align.CENTER);
                return;
            }
            text(c, "KAMU GUGUR", cx, H - 62 * u, 20, 0xffff6b6b, Paint.Align.CENTER);
            if (v != s) text(c, "Menonton " + v.name + "  ·  ketuk layar untuk ganti", cx, H - 38 * u, 13, Color.WHITE, Paint.Align.CENTER);
            if (game.phase == Game.ROUND_OVER) text(c, game.banner, cx, H * .42f, 30, 0xffffd54a, Paint.Align.CENTER);
            return;
        }
        // tombol
        if (stickOn) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * u); p.setColor(0x88ffffff); c.drawCircle(stickX, stickY, 55 * u, p); }
        float bx = stickOn ? stickX : 100 * u, by = stickOn ? stickY : H - 100 * u;
        p.setStyle(Paint.Style.FILL); p.setColor(0x66ffffff); c.drawCircle(bx + knobX, by + knobY, 20 * u, p);
        button(c, "fire", "TEMBAK", false, 0xaae23c00, 42);
        button(c, "fire2", "TEMBAK", false, 0x77141822, 29);
        button(c, "jump", "LOMPAT", false, 0x77141822, 29);
        button(c, "crouch", s.crouch ? "BERDIRI" : "JONGKOK", s.crouch, 0x77141822, 29);
        button(c, "ads", "SCOPE", game.ads, 0x77141822, 29);
        button(c, "reload", "RELOAD", false, 0x77141822, 29);
        button(c, "skill", game.skillWait > 0 ? String.valueOf((int) Math.ceil(game.skillWait)) : Data.SKILL_NAME[Data.skill(s.skinChar)], false, game.skillWait > 0 ? 0x77141822 : 0xaa8a5a00, 29);
        button(c, "spray", "SPRAY", false, 0x77141822, 10);
        button(c, "chat", "CHAT", chatOpen, 0x77141822, 8);
        button(c, "emote", "EMOT", emoteOpen, 0x77141822, 8);
        button(c, "gloo", "GLOO " + s.gloo, false, 0x88106a9a, 29);
        button(c, "med", "", false, 0x77141822, 10);
        RectF med = rect("med");
        c.drawBitmap(image("medkit"), null, new RectF(med.left + med.width() * .14f, med.top + med.height() * .09f, med.left + med.width() * .79f, med.bottom - med.height() * .09f), p);
        text(c, game.heal > 0 ? String.format("%.1f", game.heal) : "x" + s.meds, med.right - 4 * u, med.bottom - 5 * u, 12, Color.WHITE, Paint.Align.RIGHT);
        button(c, "slot0", s.w[0] < 0 ? "-" : Data.NAME[s.w[0]], s.cur == 0, 0x77141822, 10);
        button(c, "slot1", s.w[1] < 0 ? "-" : Data.NAME[s.w[1]], s.cur == 1, 0x77141822, 10);
        button(c, "slot2", s.w[2] < 0 ? "-" : Data.NAME[s.w[2]], s.cur == 2, 0x77141822, 10);
        button(c, "quit", "✕", false, 0x77141822, 8);
        Game.Loot near = s.alive ? game.nearLoot() : null;
        if (near != null) button(c, "pick", "AMBIL " + Data.NAME[near.kind], false, 0xcc3a2c00, 10);

        float hx = cx - 130 * u;
        text(c, "❤ " + (int) Math.ceil(Math.max(0, s.hp)), hx, 364 * u, 14, Color.WHITE, Paint.Align.LEFT);
        text(c, game.reload > 0 ? "ISI ULANG..." : s.ammo[s.cur] + " / ∞", hx + 260 * u, 364 * u, 14, Color.WHITE, Paint.Align.RIGHT);
        fill(c, new RectF(hx, 368 * u, hx + 260 * u, 374 * u), 0x88000000, 3);
        fill(c, new RectF(hx, 368 * u, hx + 260 * u * Math.max(0, Math.min(100, s.armor)) / 100, 374 * u), 0xff3fa9ff, 3);
        fill(c, new RectF(hx, 376 * u, hx + 260 * u, 385 * u), 0x88000000, 3);
        fill(c, new RectF(hx, 376 * u, hx + 260 * u * Math.max(0, Math.min(1, s.hp / s.maxHp)), 385 * u), 0xff4cd964, 3);

        if (game.phase == Game.BUY) {
            fill(c, new RectF(cx - 250 * u, 50 * u, cx + 250 * u, 282 * u), 0xee11131b, 14);
            text(c, game.banner + "  ·  TOKO (" + (int) Math.ceil(game.phaseTime) + " dtk)", cx, 74 * u, 16, 0xffff8a3d, Paint.Align.CENTER);
            text(c, "Koin pertandingan: " + s.coins, cx, 96 * u, 14, 0xffffd54a, Paint.Align.CENTER);
            for (int i = 0; i < Data.SHOP_TABS.length; i++) {
                RectF r = rect("tab" + i);
                fill(c, r, i == shopTab ? 0xffe2520a : 0xff2c3348, 8);
                text(c, Data.SHOP_TABS[i], r.centerX(), r.centerY() + 4 * u, 11, Color.WHITE, Paint.Align.CENTER);
            }
            int[] items = Data.shop(shopTab);
            for (int i = 0; i < items.length; i++) {
                int item = items[i];
                RectF r = rect("buy" + i);
                boolean owned = s.w[1] == item || s.w[2] == item || (item == Data.ARMOR && s.armor >= 100);
                boolean can = s.coins >= Data.PRICE[item] && !owned;
                fill(c, r, owned ? 0xff1d5c2a : can ? 0xff2c3348 : 0xff1c1f29, 10);
                p.setColor(Color.WHITE); p.setAlpha(can || owned ? 255 : 90);
                c.drawBitmap(image("item_" + (Data.isGun(item) ? Data.CLS[item] : item)), null, new RectF(r.centerX() - 35 * u, r.top + 2 * u, r.centerX() + 35 * u, r.top + 30 * u), p);
                p.setAlpha(255);
                text(c, Data.NAME[item], r.centerX(), r.top + 44 * u, 12, can || owned ? Color.WHITE : 0xff777777, Paint.Align.CENTER);
                text(c, owned ? "DIMILIKI" : String.valueOf(Data.PRICE[item]), r.centerX(), r.top + 58 * u, 11, can ? 0xffffd54a : 0xff888888, Paint.Align.CENTER);
            }
        } else if (game.phase == Game.ROUND_OVER) {
            text(c, game.banner, cx, H * .42f, 30, 0xffffd54a, Paint.Align.CENTER);
        }
        if (chatOpen) for (int n = 0; n < Game.CHATS.length; n++) {
            fill(c, chatRect(n), 0xee1b2233, 8);
            text(c, Game.CHATS[n], chatRect(n).centerX(), chatRect(n).centerY() + 4 * u, 12, Color.WHITE, Paint.Align.CENTER);
        }
    }
}
