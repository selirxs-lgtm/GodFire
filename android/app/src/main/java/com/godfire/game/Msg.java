package com.godfire.game;

import java.io.*;

/** Satu pesan jaringan / kejadian game. */
public final class Msg {
    public static final int HELLO = 1, WELCOME = 2, BUSY = 3, LOBBY = 4, START = 5, BEACON = 6, LEAVE = 7,
            SNAP = 10, STATE = 11, SHOT = 12, HIT = 13, PICK = 14, HEAL = 15, BUY = 16,
            WALL = 17, WALL_ADD = 28,
            SKILL = 18, SKILL_FX = 29,
            SPRAY = 19, SPRAY_FX = 30,
            CHAT = 31, CHAT_FX = 32,
            EMOTE = 33, EMOTE_FX = 34,
            HURT = 20, KILL = 21, LOOT_ADD = 22, LOOT_DEL = 23, GOT = 24, ROUND = 25, ROUND_END = 26, END = 27;
    public int type;
    public String from = "", to = "";
    public int[] i = new int[0];
    public float[] f = new float[0];
    public String[] s = new String[0];

    public Msg(int type) { this.type = type; }
    public Msg i(int... v) { i = v; return this; }
    public Msg f(float... v) { f = v; return this; }
    public Msg s(String... v) { s = v; return this; }

    public byte[] bytes() {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(b);
            o.writeByte(type); o.writeUTF(from); o.writeUTF(to);
            o.writeShort(i.length); for (int v : i) o.writeInt(v);
            o.writeShort(f.length); for (float v : f) o.writeFloat(v);
            o.writeShort(s.length); for (String v : s) o.writeUTF(v);
            return b.toByteArray();
        } catch (IOException e) { throw new RuntimeException(e); }
    }
    /** null kalau data rusak (broker publik, siapa saja bisa mengirim apa saja). */
    public static Msg read(byte[] data) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            Msg m = new Msg(in.readByte());
            m.from = in.readUTF(); m.to = in.readUTF();
            int n = in.readShort(); if (n < 0 || n > 2000) return null;
            m.i = new int[n]; for (int k = 0; k < n; k++) m.i[k] = in.readInt();
            n = in.readShort(); if (n < 0 || n > 2000) return null;
            m.f = new float[n]; for (int k = 0; k < n; k++) m.f[k] = in.readFloat();
            n = in.readShort(); if (n < 0 || n > 64) return null;
            m.s = new String[n]; for (int k = 0; k < n; k++) m.s[k] = in.readUTF();
            return m;
        } catch (IOException e) { return null; }
    }
}
