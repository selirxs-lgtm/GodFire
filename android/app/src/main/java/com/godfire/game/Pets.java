package com.godfire.game;

/** Bentuk pet: {x, y, z, lebar, tinggi, tebal, warna}; menghadap -z. */
final class Pets {
    private static final int[] COLORS = {0xff23232e, 0xffffa000, 0xff101014, 0xff35354a, 0xffe64a19, 0xffff5722, 0xffffd54a, 0xffffab40, 0xffc62828, 0xffc68642, 0xff7a4a20, 0xff9e9e9e, 0xff616161};
    /** Kucing memakai bulu abu-abu (indeks digeser saat digambar). */
    static int color(float[] box) { return COLORS[(int) box[6]]; }
    static boolean flies(int skin) { return skin - Data.firstPet() >= 2; }
    static float[][] boxes(int skin) {
        int kind = skin - Data.firstPet();
        if (kind == 2) return new float[][]{ // gagak berkacamata
                {0, .2f, 0, .26f, .24f, .4f, 0}, {0, .42f, -.2f, .2f, .2f, .2f, 0}, {0, .4f, -.36f, .08f, .06f, .14f, 1},
                {0, .46f, -.31f, .24f, .06f, .02f, 2}, {-.27f, .24f, 0, .3f, .05f, .24f, 3}, {.27f, .24f, 0, .3f, .05f, .24f, 3}, {0, .2f, .28f, .14f, .05f, .2f, 3}};
        if (kind == 3) return new float[][]{ // naga kecil
                {0, .24f, 0, .3f, .28f, .46f, 4}, {0, .48f, -.26f, .26f, .24f, .26f, 5}, {-.08f, .66f, -.22f, .05f, .14f, .05f, 6}, {.08f, .66f, -.22f, .05f, .14f, .05f, 6},
                {-.34f, .4f, .02f, .36f, .04f, .28f, 7}, {.34f, .4f, .02f, .36f, .04f, .28f, 7}, {0, .2f, .36f, .1f, .1f, .3f, 4}, {0, .5f, -.4f, .22f, .05f, .02f, 2}};
        float tall = kind == 0 ? .1f : .14f;
        float[][] four = { // anjing atau kucing berkacamata
                {0, .3f, .05f, .3f, .26f, .52f, 9}, {0, .54f, -.28f, .3f, .28f, .28f, 9}, {0, .48f, -.45f, .16f, .12f, .1f, 10},
                {-.11f, .72f, -.26f, .08f, tall, .08f, 10}, {.11f, .72f, -.26f, .08f, tall, .08f, 10}, {0, .59f, -.43f, .32f, .07f, .02f, 2},
                {-.1f, .09f, -.13f, .08f, .18f, .08f, 10}, {.1f, .09f, -.13f, .08f, .18f, .08f, 10}, {-.1f, .09f, .23f, .08f, .18f, .08f, 10}, {.1f, .09f, .23f, .08f, .18f, .08f, 10},
                {0, .46f, .36f, .06f, .24f, .06f, 10}, {0, .42f, -.14f, .32f, .05f, .05f, 8}};
        if (kind == 1) for (float[] p : four) { // kucing abu-abu
            if (p[6] == 9) p[6] = 11; else if (p[6] == 10) p[6] = 12;
        }
        return four;
    }
}
