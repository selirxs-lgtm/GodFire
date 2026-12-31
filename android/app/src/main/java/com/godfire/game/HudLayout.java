package com.godfire.game;

import android.content.SharedPreferences;
import android.graphics.RectF;

/** Letak tombol HUD dalam satuan u (tinggi layar = 390u), bisa diatur pemain. */
final class HudLayout {
    static final String[] IDS = {"fire", "fire2", "jump", "crouch", "ads", "reload", "gloo", "skill", "spray", "chat", "emote", "med", "pick", "slot0", "slot1", "slot2", "quit"};
    static final String[] LABELS = {"TEMBAK", "TEMBAK", "LOMPAT", "JONGKOK", "SCOPE", "RELOAD", "GLOO", "SKILL", "SPRAY", "CHAT", "EMOT", "MEDKIT", "AMBIL", "Pistol", "Senjata 1", "Senjata 2", "✕"};

    static RectF base(String id, float w) {
        switch (id) {
            case "fire": return r(w - 106, 232, 84, 84);
            case "fire2": return r(18, 148, 58, 58);
            case "jump": return r(w - 180, 302, 58, 58);
            case "crouch": return r(w - 92, 322, 58, 58);
            case "ads": return r(w - 88, 162, 58, 58);
            case "reload": return r(w - 180, 227, 58, 58);
            case "gloo": return r(w - 178, 150, 58, 58);
            case "skill": return r(w - 246, 150, 58, 58);
            case "chat": return r(142, 46, 44, 32);
            case "emote": return r(192, 46, 44, 32);
            case "spray": return r(w / 2 - 192, 306, 54, 40);
            case "med": return r(w / 2 + 140, 338, 56, 44);
            case "pick": return r(w - 340, 196, 140, 44);
            case "slot0": return r(w / 2 - 130, 306, 84, 40);
            case "slot1": return r(w / 2 - 42, 306, 84, 40);
            case "slot2": return r(w / 2 + 46, 306, 84, 40);
            default: return r(142, 8, 40, 32);
        }
    }
    private static RectF r(float x, float y, float w, float h) { return new RectF(x, y, x + w, y + h); }

    /** Letak dengan geseran dan ukuran pilihan pemain, selalu di dalam layar. */
    static RectF get(SharedPreferences p, String id, float w) {
        RectF b = base(id, w);
        float s = p.getFloat("hud_" + id + "_s", 1), hw = b.width() * s / 2, hh = b.height() * s / 2;
        float x = Math.max(hw, Math.min(w - hw, b.centerX() + p.getFloat("hud_" + id + "_x", 0)));
        float y = Math.max(hh, Math.min(390 - hh, b.centerY() + p.getFloat("hud_" + id + "_y", 0)));
        return new RectF(x - hw, y - hh, x + hw, y + hh);
    }
}
