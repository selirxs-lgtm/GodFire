package com.godfire.game;

import java.util.ArrayList;
import java.util.List;

/** Jadwal event. Semua dihitung dari tanggal HP, jadi jalan tanpa server. */
public final class Events {
    public static final String[] WEEK_TEXT = {"Menang 5 pertandingan", "Kumpulkan 40 kill", "15 kill lewat kepala"};
    public static final int[] WEEK_GOAL = {5, 40, 15};
    public static final int WEEK_GOLD = 300, NEW_YEAR_GOLD = 500;
    public static final String NEW_YEAR_ITEM = "Mahkota Emas";

    /** day = hari sejak 1 Januari 1970 (waktu lokal). Minggu dimulai hari Senin. */
    public static long week(long day) { return (day + 3) / 7; }
    public static int daysLeft(long day) { return 7 - (int) ((day + 3) % 7); }
    public static boolean weekend(long day) { return (day + 3) % 7 >= 5; }
    /** Mode dengan gold ganda hari ini. */
    public static int modeOfDay(long day) { return (int) (day % 4); }
    public static int goldTimes(long day, int mode) { return weekend(day) || mode == modeOfDay(day) ? 2 : 1; }
    /** month 1..12. */
    public static boolean newYear(int month, int dayOfMonth) { return month == 12 && dayOfMonth >= 25 || month == 1 && dayOfMonth <= 10; }
    /** Musim tahun baru dinamai dari tahun yang disambut. */
    public static int season(int year, int month) { return month == 12 ? year + 1 : year; }
    /** Hadiah barang untuk misi mingguan ke-k (1 atau 2); berganti tiap minggu. */
    public static int weekItem(long week, int k) {
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < Data.SKINS.length; i++) {
            Data.Skin s = Data.SKINS[i];
            if (s.rarity >= 2 && s.kind >= Data.HAIR && !s.name.equals(NEW_YEAR_ITEM)) pool.add(i);
        }
        return pool.get((int) Math.floorMod(week * 7 + k * 11, (long) pool.size()));
    }
}
