package com.godfire.game;

/** Semua angka penting game. */
public final class Data {
    public static final int TDM = 0, BR = 1, DUEL = 2, ZOMBIE = 3;
    public static final int WAVES = 5, ZOMBIES = 25, ZOMBIE_KILL_COINS = 80;
    public static final String[] MODE_NAME = {"4 VS 4", "BATTLE ROYALE", "1 VS 1", "ZOMBIE MAFIA"};
    public static int players(int mode) { return mode == BR ? 16 : mode == DUEL ? 2 : mode == ZOMBIE ? 4 : 8; }
    public static float mapSize(int mode) { return mode == BR ? 100 : mode == DUEL ? 30 : 44; }
    public static int winRounds(int mode) { return mode == DUEL ? 3 : mode == ZOMBIE ? WAVES : WIN_ROUNDS; }

    public static final int PISTOL = 0, SMG = 1, SHOTGUN = 2, AR = 3, SNIPER = 4, MED = 5, ARMOR = 6;
    // senjata tambahan: nama, kelas, pengali damage, pengali jeda tembak, isi peluru
    private static final Object[][] EXTRA = {
        {"MP5", SMG, 1.05f, 1.0f, 30}, {"MP40", SMG, 1.1f, 1.05f, 25}, {"UMP45", SMG, 1.25f, 1.3f, 25}, {"P90", SMG, .9f, .85f, 50},
        {"Vector", SMG, .95f, .75f, 33}, {"UZI", SMG, .85f, .8f, 32}, {"Thompson", SMG, 1.15f, 1.15f, 42},
        {"M1014", SHOTGUN, 1.0f, .55f, 7}, {"M1887", SHOTGUN, 1.45f, .9f, 2}, {"SPAS-12", SHOTGUN, 1.2f, 1.0f, 5}, {"MAG-7", SHOTGUN, .95f, .75f, 8}, {"AA-12", SHOTGUN, .7f, .35f, 20},
        {"AK47", AR, 1.2f, 1.2f, 30}, {"M4A1", AR, .95f, .9f, 30}, {"SCAR", AR, 1.05f, 1.05f, 30}, {"Groza", AR, 1.15f, 1.0f, 30},
        {"FAMAS", AR, .9f, .8f, 25}, {"AUG", AR, 1.0f, .95f, 30}, {"XM8", AR, .95f, 1.0f, 40}, {"M14", AR, 1.7f, 2.1f, 15},
        {"AWM", SNIPER, 1.25f, 1.15f, 5}, {"M82B", SNIPER, 1.4f, 1.4f, 4}, {"Kar98K", SNIPER, .95f, .9f, 5}, {"SVD", SNIPER, .6f, .45f, 10}, {"M24", SNIPER, 1.0f, .95f, 6},
    };
    public static final int GUNS = 7 + 25;
    public static final String[] NAME = new String[GUNS];
    public static final int[] CLS = new int[GUNS], MAG = new int[GUNS], PELLETS = new int[GUNS], PRICE = new int[GUNS];
    public static final float[] DMG = new float[GUNS], RATE = new float[GUNS], RELOAD = new float[GUNS], SPREAD = new float[GUNS], RANGE = new float[GUNS], LEN = new float[GUNS];
    static {
        String[] name = {"Pistol", "SMG", "Shotgun", "AR-GOD", "Sniper", "Medkit", "Armor"};
        float[] dmg = {18, 14, 12, 21, 85}, rate = {.28f, .085f, .85f, .12f, 1.3f}, reload = {1.1f, 1.6f, 2.3f, 1.9f, 2.7f};
        float[] spread = {.012f, .028f, .075f, .016f, .002f}, range = {80, 60, 28, 130, 300}, len = {.35f, .55f, .75f, .8f, 1.1f};
        int[] mag = {12, 30, 6, 30, 5}, price = {0, 900, 1100, 2000, 2800, 300, 600};
        for (int i = 0; i < 7; i++) {
            NAME[i] = name[i]; PRICE[i] = price[i]; CLS[i] = i < 5 ? i : -1; PELLETS[i] = i == SHOTGUN ? 8 : 1;
            if (i < 5) { DMG[i] = dmg[i]; RATE[i] = rate[i]; RELOAD[i] = reload[i]; SPREAD[i] = spread[i]; RANGE[i] = range[i]; LEN[i] = len[i]; MAG[i] = mag[i]; }
        }
        for (int k = 0; k < EXTRA.length; k++) {
            int i = 7 + k, c = (Integer) EXTRA[k][1];
            float hit = (Float) EXTRA[k][2], wait = (Float) EXTRA[k][3];
            NAME[i] = (String) EXTRA[k][0]; CLS[i] = c; MAG[i] = (Integer) EXTRA[k][4]; PELLETS[i] = PELLETS[c];
            DMG[i] = dmg[c] * hit; RATE[i] = rate[c] * wait; RELOAD[i] = reload[c]; SPREAD[i] = spread[c]; RANGE[i] = range[c];
            LEN[i] = len[c] * (.85f + (k % 4) * .1f);
            PRICE[i] = Math.round(price[c] * (.85f + hit / wait * .3f) / 50) * 50;
        }
    }
    public static final int LEGS = 0, BODY = 1, CHEST = 2, HEAD = 3;
    public static final String[] ZONE_NAME = {"KAKI", "BADAN", "DADA", "KEPALA"};
    /** Pengali per kelas senjata: kaki, badan, dada, kepala. */
    private static final float[][] ZONE = {{.75f, 1, 1.2f, 2.1f}, {.7f, 1, 1.1f, 1.6f}, {.7f, 1, 1.2f, 1.4f}, {.7f, 1, 1.15f, 1.85f}, {.6f, 1, 1.25f, 2.6f}};
    /** Damage satu peluru senjata g di bagian tubuh tertentu. */
    public static float hit(int g, int zone) { return DMG[g] * ZONE[CLS[g]][Math.max(LEGS, Math.min(HEAD, zone))]; }
    public static boolean isGun(int k) { return k >= 0 && k < GUNS && CLS[k] >= 0; }
    /** Semua senjata satu kelas. */
    public static int[] ofClass(int c) {
        int n = 0;
        int[] all = new int[GUNS];
        for (int i = 0; i < GUNS; i++) if (CLS[i] == c) all[n++] = i;
        return java.util.Arrays.copyOf(all, n);
    }
    // Toko (pakai KOIN pertandingan, bukan gold)
    public static final String[] SHOP_TABS = {"SMG", "SHOTGUN", "RIFLE", "SNIPER", "ALAT"};
    public static int[] shop(int tab) { return tab == 4 ? new int[]{ARMOR, MED} : ofClass(tab + 1); }

    /** Tim yang lebih dulu menang sebanyak ini memenangkan pertandingan. */
    public static final int WIN_ROUNDS = 4;
    public static final int[] ROUND_COINS = {800, 1800, 2600, 3400};
    public static final int KILL_COINS = 300, WIN_COINS = 500;

    public static final String[] RANKS = {"Bronze", "Silver", "Gold", "Platinum", "Diamond", "Master", "Elit Master"};
    public static final int ELITE_MAX = 10000;
    public static int rankIndex(int rp) { return Math.min(6, rp / 100); }
    /** 0 kalau belum Elit Master. */
    public static int eliteLevel(int rp) { return rp < 600 ? 0 : Math.min(ELITE_MAX, (rp - 600) / 100 + 1); }
    public static String rankName(int rp) { return eliteLevel(rp) > 0 ? "Elit Master " + eliteLevel(rp) : RANKS[rankIndex(rp)]; }
    public static String rankLabel(int rp) { return rankName(rp) + "  " + rp % 100 + "/100"; }

    public static final int SPIN_COST = 100, DUP_REFUND = 30;
    public static final String[] RARITY = {"Biasa", "Langka", "Epik", "Legenda"};
    public static final int[] RARITY_WEIGHT = {60, 28, 10, 2};
    public static final int[] RARITY_COLOR = {0xff9aa4b2, 0xff3fa9ff, 0xffc061ff, 0xffffb000};
    public static final int GUN = 0, CHAR = 1, CROSS = 2, WALL = 3, PET = 4;
    public static final int SNIPER_ONLY = 1, DOUBLE_HP = 2, LOW_GRAVITY = 4;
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
        new Skin(CHAR, "Jaket Jalanan", 0, 0x4f8a5b), new Skin(CHAR, "Ninja Merah", 1, 0xb71c1c),
        new Skin(CHAR, "Samurai Biru", 2, 0x1e4fd9), new Skin(CHAR, "Jas Mafia", 3, 0x2b2b33),
        new Skin(GUN, "Senjata Naga Merah", 0, 0xc62828),
        new Skin(GUN, "Senjata Harimau", 0, 0xff8f00),
        new Skin(GUN, "Senjata Ular Zamrud", 0, 0x00a86b),
        new Skin(GUN, "Senjata Petir Biru", 1, 0x2962ff),
        new Skin(GUN, "Senjata Lava", 1, 0xff3d00),
        new Skin(GUN, "Senjata Tengkorak Ungu", 2, 0x8e24aa),
        new Skin(GUN, "Senjata Kristal Pink", 1, 0xff80ab),
        new Skin(GUN, "Senjata Racun", 0, 0x76ff03),
        new Skin(GUN, "Senjata Baja Hitam", 0, 0x546e7a),
        new Skin(GUN, "Senjata Pelangi", 2, 0xff4081),
        new Skin(GUN, "Senjata Karbon", 0, 0x37474f),
        new Skin(GUN, "Senjata Bunga Api", 1, 0xffab00),
        new Skin(GUN, "Senjata Samudra Dalam", 1, 0x01579b),
        new Skin(GUN, "Senjata Gurun Malam", 0, 0x8d6e63),
        new Skin(GUN, "Senjata Salju Darah", 2, 0xb71c1c),
        new Skin(GUN, "Senjata Cyber Kuning", 1, 0xffea00),
        new Skin(GUN, "Senjata Mafia Merah", 3, 0xd50000),
        new Skin(GUN, "Senjata Hutan Malam", 0, 0x33691e),
        new Skin(GUN, "Senjata Galaksi Hijau", 2, 0x00e676),
        new Skin(GUN, "Senjata Emas Hitam", 3, 0xffc107),
        new Skin(GUN, "Senjata Jingga Loreng", 0, 0xef6c00),
        new Skin(GUN, "Senjata Biru Digital", 0, 0x1e88e5),
        new Skin(GUN, "Senjata Ombak Toska", 1, 0x1de9b6),
        new Skin(GUN, "Senjata Sarang Lebah", 1, 0xffb300),
        new Skin(GUN, "Senjata Sirkuit Merah", 2, 0xff1744),
        new Skin(GUN, "Senjata Awan Ungu", 1, 0x7c4dff),
        new Skin(GUN, "Senjata Retak Es", 2, 0x80d8ff),
        new Skin(GUN, "Senjata Fajar", 1, 0xff7043),
        new Skin(GUN, "Senjata Hantu Putih", 2, 0xeceff1),
        new Skin(GUN, "Senjata Raja Api", 3, 0xff6d00),
        new Skin(WALL, "Gloo Es", 0, 0x81d4fa),
        new Skin(WALL, "Gloo Batu", 0, 0x90a4ae),
        new Skin(WALL, "Gloo Kayu", 0, 0xa1887f),
        new Skin(WALL, "Gloo Baja", 0, 0x78909c),
        new Skin(WALL, "Gloo Lava", 1, 0xff5722),
        new Skin(WALL, "Gloo Neon", 1, 0x00e5ff),
        new Skin(WALL, "Gloo Sakura", 1, 0xf48fb1),
        new Skin(WALL, "Gloo Toska", 1, 0x26a69a),
        new Skin(WALL, "Gloo Galaksi", 2, 0x7e57c2),
        new Skin(WALL, "Gloo Racun", 2, 0x9ccc65),
        new Skin(WALL, "Gloo Emas", 3, 0xffca28),
        new Skin(WALL, "Gloo GODFIRE", 3, 0xff6f00),
        new Skin(PET, "Anjing Mafia", 0, 0xc68642), new Skin(PET, "Kucing Bos", 1, 0x9e9e9e),
        new Skin(PET, "Gagak Hitam", 2, 0x35354a), new Skin(PET, "Naga Kecil", 3, 0xff5722),
    };
    public static final String[] SKILL_NAME = {"DASH API", "ASAP EMAS", "SHIELD"};
    public static final float SKILL_COOL = 20;
    /** Skill mengikuti baju: 0 dash, 1 asap, 2 perisai. */
    public static int skill(int skin) {
        switch (skin) {
            case 8: case 17: case 19: case 10: return 1;
            case 11: case 12: case 18: return 2;
            default: return 0;
        }
    }
    /** Gaya baju: warna celana, jenis kepala (0 topi, 1 helm, 2 ikat kepala, 3 tudung, 4 fedora), warna aksen. */
    public static int[] outfit(int skin) {
        switch (skin) {
            case 8: return new int[]{0x15171d, 3, 0x6a5acd};
            case 9: return new int[]{0x4a3420, 0, 0xffab40};
            case 10: return new int[]{0x3b1530, 2, 0xff6fa5};
            case 11: return new int[]{0x1d4f66, 1, 0xb3f0ff};
            case 12: return new int[]{0x5a2a05, 1, 0xff5a00};
            case 16: return new int[]{0x2d4a7c, 0, 0xe8e8e8};
            case 17: return new int[]{0x1a1a1f, 3, 0xff3030};
            case 18: return new int[]{0x14244f, 1, 0xffc107};
            case 19: return new int[]{0x17171c, 4, 0xc62828};
            default: return new int[]{0x333a48, 0, 0xffc107};
        }
    }
    /** Skin yang punya pola sendiri (senjata dan baju). */
    public static boolean patterned(int skin) { return skin >= 0 && skin < SKINS.length && SKINS[skin].kind != CROSS && SKINS[skin].kind != PET; }
    public static int firstPet() { for (int i = 0; i < SKINS.length; i++) if (SKINS[i].kind == PET) return i; return SKINS.length; }
    public static final String[] BOT_NAMES = {"Rambo", "Joko", "Ucup", "Naga", "Elang", "Macan", "Kancil", "Bagas", "Raka", "Dewa", "Sinta", "Bima", "Gatot", "Arjuna", "Srikandi", "Petir", "Komodo", "Garuda", "Badak", "Hiu"};
}
