package com.godfire.game;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Hadiah login dan misi harian. */
final class Daily {
    static final String[] TEXT = {"Menang 3x (4 VS 4 atau 1 VS 1)", "10 kill lewat kepala", "Main 2x Battle Royale"};
    static final int[] GOAL = {3, 10, 2}, GOLD = {100, 80, 60};

    /** Ganti hari: reset misi dan beri hadiah login. Mengembalikan gold hadiah (0 kalau sudah). */
    static int refresh(SharedPreferences p) {
        long now = System.currentTimeMillis(), today = (now + TimeZone.getDefault().getOffset(now)) / 86400000L, last = p.getLong("day", 0);
        if (today == last) return 0;
        int streak = today == last + 1 ? p.getInt("streak", 0) + 1 : 1;
        int bonus = 30 + 10 * (Math.min(streak, 7) - 1);
        SharedPreferences.Editor e = p.edit().putLong("day", today).putInt("streak", streak).putInt("gold", p.getInt("gold", 0) + bonus);
        for (int i = 0; i < GOAL.length; i++) e.remove("m" + i);
        e.apply();
        return bonus;
    }
    /** Catat hasil pertandingan; mengembalikan misi yang baru selesai. */
    static List<String> record(SharedPreferences p, int mode, boolean win, int headshots) {
        refresh(p);
        int[] add = {win && (mode == Data.TDM || mode == Data.DUEL) ? 1 : 0, headshots, mode == Data.BR ? 1 : 0};
        List<String> done = new ArrayList<>();
        int gold = 0;
        SharedPreferences.Editor e = p.edit();
        for (int i = 0; i < GOAL.length; i++) {
            int before = p.getInt("m" + i, 0), after = before + add[i];
            e.putInt("m" + i, after);
            if (before < GOAL[i] && after >= GOAL[i]) { gold += GOLD[i]; done.add(TEXT[i] + " (+" + GOLD[i] + " gold)"); }
        }
        e.putInt("gold", p.getInt("gold", 0) + gold).apply();
        return done;
    }
}
