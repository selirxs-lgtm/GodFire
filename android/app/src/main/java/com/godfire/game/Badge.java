package com.godfire.game;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Logo rank digambar langsung; tiap level Elit Master beda warna, bentuk, hiasan, dan angka. */
final class Badge extends Drawable {
    private static final int[] BASE = {0xffa9672c, 0xffaab4c4, 0xffe0a800, 0xff35b8a8, 0xff4a8cff, 0xffb04cff};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int rp;
    Badge(int rp) { this.rp = rp; }

    private static Path star(float x, float y, float r, float inner, int points, float turn) {
        Path s = new Path();
        for (int i = 0; i < points * 2; i++) {
            double a = turn + i * Math.PI / points - Math.PI / 2;
            float d = i % 2 == 0 ? r : r * inner, px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
            if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
        }
        s.close();
        return s;
    }
    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float x = b.exactCenterX(), y = b.exactCenterY(), r = Math.min(b.width(), b.height()) * .48f;
        int elite = Data.eliteLevel(rp), tier = Data.rankIndex(rp);
        int color = elite == 0 ? BASE[tier] : Color.HSVToColor(new float[]{(elite * 47) % 360, .85f, 1});
        int points = elite == 0 ? 3 + tier : 5 + elite % 8;
        float inner = elite == 0 ? .72f : .6f + (elite / 8 % 4) * .08f;
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawPath(star(x, y, r, inner, points, 0), p);
        p.setColor(0xff14161f); c.drawCircle(x, y, r * .56f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .07f); p.setColor(elite > 0 ? 0xffffd54a : color);
        c.drawCircle(x, y, r * .56f, p);
        p.setStyle(Paint.Style.FILL);
        if (elite > 0) { // mahkota
            p.setColor(0xffffd54a);
            Path crown = new Path();
            crown.moveTo(x - r * .3f, y - r * .6f);
            int teeth = 3 + Math.min(4, String.valueOf(elite).length() - 1);
            for (int i = 0; i < teeth; i++) {
                crown.lineTo(x - r * .3f + r * .6f * (i + .5f) / teeth, y - r);
                crown.lineTo(x - r * .3f + r * .6f * (i + 1) / teeth, y - r * .72f);
            }
            crown.lineTo(x + r * .3f, y - r * .6f);
            crown.close();
            c.drawPath(crown, p);
        }
        String label = elite > 0 ? String.valueOf(elite) : Data.RANKS[tier].substring(0, 1);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(r * (label.length() > 3 ? .38f : .55f));
        c.drawText(label, x, y + p.getTextSize() * .36f, p);
    }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
