package com.godfire.game;

public final class Actor {
    public int id, team, skinGun = -1, skinChar = -1;
    public String name;
    public boolean bot, alive = true, ground, crouch;
    public float x, y, z, vy, yaw, pitch, hp = 100, armor, safe;
    public int kills, deaths, place, coins, meds = 1, cur, gloo = 3;
    /** slot 0 selalu pistol, slot 1 dan 2 untuk senjata. */
    public final int[] w = {Data.PISTOL, -1, -1};
    public final int[] ammo = {Data.MAG[0], 0, 0};
    boolean gone;
    // otak bot
    float cool = 1, react, think, detour, dir, strafe = 1;
    Actor target;
    float[] goal, lastSeen;
    float memory;

    public int gun() { return w[cur] < 0 ? Data.PISTOL : w[cur]; }
    public void give(int slot, int weapon) { w[slot] = weapon; ammo[slot] = weapon < 0 ? 0 : Data.MAG[weapon]; }
}
