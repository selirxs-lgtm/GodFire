package com.godfire.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Layar atur HUD: seret tombol untuk memindahkan, lalu perbesar atau perkecil. */
final class HudEditor extends View {
    private final SharedPreferences prefs;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String picked = "fire";
    private float u = 1, lastX, lastY;
    private boolean dragging;

    HudEditor(Context c, SharedPreferences prefs) { super(c); this.prefs = prefs; setBackgroundColor(0xff1b2233); }

    private float wide() { return getWidth() / u; }
    void resize(float step) {
        float s = Math.max(.6f, Math.min(1.8f, prefs.getFloat("hud_" + picked + "_s", 1) + step));
        prefs.edit().putFloat("hud_" + picked + "_s", s).apply();
        invalidate();
    }
    void reset() {
        SharedPreferences.Editor e = prefs.edit();
        for (String id : HudLayout.IDS) e.remove("hud_" + id + "_x").remove("hud_" + id + "_y").remove("hud_" + id + "_s");
        e.apply();
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / u, y = e.getY() / u;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            dragging = false;
            for (String id : HudLayout.IDS) if (HudLayout.get(prefs, id, wide()).contains(x, y)) { picked = id; dragging = true; }
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && dragging) {
            RectF now = HudLayout.get(prefs, picked, wide()), base = HudLayout.base(picked, wide());
            prefs.edit().putFloat("hud_" + picked + "_x", now.centerX() + x - lastX - base.centerX())
                    .putFloat("hud_" + picked + "_y", now.centerY() + y - lastY - base.centerY()).apply();
        }
        lastX = x; lastY = y;
        invalidate();
        return true;
    }
    @Override protected void onDraw(Canvas c) {
        u = getHeight() / 390f;
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < HudLayout.IDS.length; i++) {
            RectF r = HudLayout.get(prefs, HudLayout.IDS[i], wide());
            r = new RectF(r.left * u, r.top * u, r.right * u, r.bottom * u);
            boolean on = HudLayout.IDS[i].equals(picked);
            float round = Math.min(r.width(), r.height()) * .35f;
            p.setStyle(Paint.Style.FILL); p.setColor(on ? 0xbb965a00 : 0x88000000);
            c.drawRoundRect(r, round, round, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * u); p.setColor(on ? 0xffffb000 : 0x88ffffff);
            c.drawRoundRect(r, round, round, p);
            p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setTextSize(11 * u);
            c.drawText(HudLayout.LABELS[i], r.centerX(), r.centerY() + 4 * u, p);
        }
        p.setTextSize(14 * u); p.setColor(0xffffd54a);
        c.drawText("Seret tombol untuk memindahkan", getWidth() / 2f, 84 * u, p);
    }
}
