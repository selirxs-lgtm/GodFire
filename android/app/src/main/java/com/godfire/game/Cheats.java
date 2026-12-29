package com.godfire.game;

/** Menu admin. Hanya berlaku lawan bot atau sebagai pembuat custom room. */
public final class Cheats {
    public static final String[] TABS = {"AIM", "VISUAL", "LAINNYA"};
    public static final String[][] NAMES = {
        {"Aimbot Kepala", "Aimbot Badan", "Aimbot Tembus Tembok", "Aimbot 360\u00b0", "Selalu Headshot",
         "Tanpa Recoil", "Peluru Lurus", "Jarak Tak Terbatas", "Tembak Otomatis", "Peluru Tembus Tembok"},
        {"ESP Kotak", "ESP Nama", "ESP Jarak", "ESP Darah", "ESP Garis",
         "ESP Senjata Jatuh", "Radar Musuh", "Musuh Tembus Pandang", "Layar Lebar", "Tanpa Kabut"},
        {"Kebal", "Peluru Tak Habis", "Tembak Cepat", "Damage 5x", "Lari Cepat",
         "Lompat Tinggi", "Darah Penuh Terus", "Armor Penuh Terus", "Koin Tak Habis", "Bekukan Bot"},
    };
    public static final int AIM = 0, VIS = 1, MISC = 2;
    private final boolean[][] on = new boolean[3][10];
    public boolean get(int tab, int i) { return on[tab][i]; }
    public void toggle(int tab, int i) { on[tab][i] = !on[tab][i]; }
}
