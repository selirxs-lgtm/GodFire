package com.godfire.game;

/** Menu admin. Hanya berlaku lawan bot atau sebagai pembuat custom room. */
public final class Cheats {
    public static final String[] TABS = {"AIM", "VISUAL", "LAINNYA"};
    public static final String[][] NAMES = {
        {"Aimbot Kepala", "Aimbot Badan", "Aimbot Tembus Tembok", "Aimbot 360\u00b0", "Selalu Headshot",
         "Tanpa Recoil", "Peluru Lurus", "Jarak Tak Terbatas", "Tembak Otomatis", "Peluru Tembus Tembok",
         "AIM Silent", "Silent Tembus Tembok", "Silent Hanya di Layar", "Sekali Tembak Mati", "Peluru Ledak",
         "Incar Darah Terendah", "Aim Lengket Super", "Sniper Tanpa Scope", "Reload Instan"},
        {"ESP Kotak", "ESP Nama", "ESP Jarak", "ESP Darah", "ESP Garis",
         "ESP Senjata Jatuh", "Radar Musuh", "Musuh Tembus Pandang", "Layar Lebar", "Tanpa Kabut",
         "ESP Tulang", "ESP Senjata Musuh", "ESP Angka Darah", "Panah Arah Musuh", "Garis Target Silent",
         "Jumlah Musuh", "Mode Malam", "Awas Musuh Dekat"},
        {"Kebal", "Peluru Tak Habis", "Tembak Cepat", "Damage 5x", "Lari Cepat",
         "Lompat Tinggi", "Darah Penuh Terus", "Armor Penuh Terus", "Koin Tak Habis", "Bekukan Bot",
         "Medkit Tak Habis", "Skill Tanpa Jeda", "Hisap Darah", "Jalan Tembus Tembok", "Terbang",
         "Kebal Zona BR", "Teleport ke Musuh", "Bot Tak Bisa Nembak"},
    };
    public static final int AIM = 0, VIS = 1, MISC = 2;
    public static final int SILENT = 10, SILENT_WALL = 11, SILENT_FOV = 12, ONE_HIT = 13, BOOM = 14, WEAKEST = 15, STICKY = 16, NOSCOPE = 17, FAST_RELOAD = 18; // tab AIM
    public static final int SKELETON = 10, ENEMY_GUN = 11, HP_TEXT = 12, ARROWS = 13, AIM_LINE = 14, COUNT = 15, NIGHT = 16, NEAR = 17; // tab VISUAL
    public static final int MEDS = 10, NO_COOL = 11, VAMPIRE = 12, NOCLIP = 13, FLY = 14, NO_ZONE = 15, TELEPORT = 16, BOTS_DISARMED = 17; // tab LAINNYA
    /** Bagian tubuh yang diincar AIM Silent (Data.LEGS..Data.HEAD). */
    public int zone = Data.HEAD;
    private final boolean[][] on = {new boolean[NAMES[0].length], new boolean[NAMES[1].length], new boolean[NAMES[2].length]};
    public boolean get(int tab, int i) { return on[tab][i]; }
    public void toggle(int tab, int i) { on[tab][i] = !on[tab][i]; }
}
