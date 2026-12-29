package com.godfire.game;

/** Semua angka penting game. */
public final class Data {
    public static final int TDM = 0, BR = 1;
    public static final int PISTOL = 0, SMG = 1, SHOTGUN = 2, AR = 3, SNIPER = 4, MED = 5, ARMOR = 6;
    public static final String[] NAME = {"Pistol", "SMG", "Shotgun", "AR-GOD", "Sniper", "Medkit", "Armor"};
    public static final float[] DMG = {18, 14, 12, 21, 85};
    public static final float[] RATE = {.28f, .085f, .85f, .12f, 1.3f};
    public static final int[] MAG = {12, 30, 6, 30, 5};
    public static final float[] RELOAD = {1.1f, 1.6f, 2.3f, 1.9f, 2.7f};
    public static final float[] SPREAD = {.012f, .028f, .075f, .016f, .002f};
    public static final float[] RANGE = {80, 60, 28, 130, 300};
    public static final int[] PELLETS = {1, 1, 8, 1, 1};
    public static final float[] LEN = {.35f, .55f, .75f, .8f, 1.1f};

    // Toko 4 vs 4 (pakai KOIN pertandingan, bukan gold)
    public static final int[] SHOP = {SMG, SHOTGUN, AR, SNIPER, ARMOR, MED};
    public static final int[] PRICE = {0, 900, 1100, 2000, 2800, 300, 600};
    /** Tim yang lebih dulu menang sebanyak ini memenangkan pertandingan. */
    public static final int WIN_ROUNDS = 4;
    public static final int[] ROUND_COINS = {800, 1800, 2600, 3400};
    public static final int KILL_COINS = 300, WIN_COINS = 500;

    public static final String[] RANKS = {"Bronze", "Silver", "Gold", "Platinum", "Diamond", "Master", "GodFire"};
    public static int rankIndex(int rp) { return Math.min(RANKS.length - 1, rp / 100); }
    public static String rankLabel(int rp) {
        return rankIndex(rp) == RANKS.length - 1 ? "GodFire " + (rp - 600) + " RP" : RANKS[rankIndex(rp)] + " " + rp % 100 + "/100";
    }

    public static final int SPIN_COST = 100, DUP_REFUND = 30;
    public static final String[] RARITY = {"Biasa", "Langka", "Epik", "Legenda"};
    public static final int[] RARITY_WEIGHT = {60, 28, 10, 2};
    public static final int[] RARITY_COLOR = {0xff9aa4b2, 0xff3fa9ff, 0xffc061ff, 0xffffb000};
    public static final int GUN = 0, CHAR = 1, CROSS = 2;
    public static final class Skin {
        public final int kind, rarity, color; public final String name;
        Skin(int kind, String name, int rarity, int color) { this.kind = kind; this.name = name; this.rarity = rarity; this.color = 0xff000000 | color; }
    }
    public static final Skin[] SKINS = {
        new Skin(GUN, "Senjata Hutan", 0, 0x3f7d3a), new Skin(GUN, "Senjata Gurun", 0, 0xc2a366), new Skin(GUN, "Senjata Salju", 0, 0xe8eef5),
        new Skin(GUN, "Senjata Samudra", 1, 0x1e6fd9), new Skin(GUN, "Senjata Bara", 1, 0xc62828),
        new Skin(GUN, "Senjata Neon", 2, 0x12f7c0), new Skin(GUN, "Senjata Void", 2, 0x8e24ff), new Skin(GUN, "GODFIRE Emas", 3, 0xffc107),
        new Skin(CHAR, "Seragam Bayangan", 0, 0x20242c), new Skin(CHAR, "Seragam Jingga", 0, 0xe67e22),
        new Skin(CHAR, "Seragam Sakura", 1, 0xff6fa5), new Skin(CHAR, "Seragam Es", 2, 0x40e0ff), new Skin(CHAR, "Armor Dewa Api", 3, 0xffc107),
        new Skin(CROSS, "Crosshair Merah", 0, 0xff3b3b), new Skin(CROSS, "Crosshair Cyan", 1, 0x00e5ff), new Skin(CROSS, "Crosshair Emas", 2, 0xffd54a),
    };
    public static final String[] BOT_NAMES = {"Rambo", "Joko", "Ucup", "Naga", "Elang", "Macan", "Kancil", "Bagas", "Raka", "Dewa", "Sinta", "Bima", "Gatot", "Arjuna", "Srikandi", "Petir", "Komodo", "Garuda", "Badak", "Hiu"};
}
