package com.godfire.game;

public final class Actor {
    /** Cheat admin: berjalan menembus tembok. */
    public boolean noclip;
    public int id, team, skinGun = -1, skinChar = -1, skinPet = -1;
    public String name;
    /** Bagian badan (Data.PARTS) lalu skin tiap senjata. */
    public int[] look = Data.emptyLook();
    /** Emot yang sedang diperagakan (-1 = tidak) dan sudah berapa detik. */
    public int emote = -1;
    public float emoteTime;
    public int gunSkin(int gun) { int s = gun >= 0 && gun < Data.GUNS ? look[Data.PARTS + gun] : -1; return s >= 0 ? s : skinGun; }
    public boolean bot, alive = true, ground, crouch;
    public float x, y, z, vy, yaw, pitch, hp = 100, armor, safe;
    public int kills, deaths, place, coins, meds = 1, cur, gloo = 3;
    /** slot 0 selalu pistol, slot 1 dan 2 untuk senjata. */
    public final int[] w = {Data.PISTOL, -1, -1};
    public final int[] ammo = {Data.MAG[0], 0, 0};
    boolean gone;
    /** 0 biasa, 1 bos DON, 2 zombie, 3 bos zombie. */
    public int kind;
    public float scale = 1, maxHp = 100, skillCool;
    float stuck, best;
    static int kindOf(String name) { return name.equals("DON") ? 1 : name.equals("Zombie") ? 2 : name.equals("Bos Zombie") ? 3 : 0; }
    /** Ukuran dan darah bos ditentukan jenis dan gelombang. */
    void shape(int wave) {
        scale = kind == 1 ? 1.25f : kind == 3 ? 1.2f + wave * .18f : 1;
        maxHp = kind == 1 ? 400 : kind == 3 ? 300 + 300 * wave : kind == 2 ? 60 + 18 * wave : 100;
    }
    // otak bot
    float cool = 1, react, think, detour, dir, strafe = 1;
    Actor target;
    float[] goal, lastSeen;
    /** Perintah quick chat dari rekan: tuju titik ini selama order detik. */
    float[] orderAt;
    float order, chatWait;
    float memory;

    public int gun() { return w[cur] < 0 ? Data.PISTOL : w[cur]; }
    public void give(int slot, int weapon) { w[slot] = weapon; ammo[slot] = weapon < 0 ? 0 : Data.MAG[weapon]; }
}
