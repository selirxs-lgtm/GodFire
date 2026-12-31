package com.godfire.game;

import java.util.Arrays;

/**
 * Model karakter membulat (bukan kotak): semua bagian dibuat dari tabung dan bola bersegmen.
 * Dipakai game (OpenGL) dan lobby. Menghadap ke -z, kaki di y=0, tinggi sekitar 2.
 */
public final class Body {
    /** Titik sudut: x,y,z, normal x,y,z, r,g,b. Tiga titik = satu segitiga. */
    public static final class Mesh {
        public static final int STRIDE = 9;
        public float[] v = new float[STRIDE * 512];
        public int size;
        void vertex(float[] p, float[] n, int color) {
            if (size + STRIDE > v.length) v = Arrays.copyOf(v, v.length * 2);
            v[size++] = p[0]; v[size++] = p[1]; v[size++] = p[2];
            v[size++] = n[0]; v[size++] = n[1]; v[size++] = n[2];
            v[size++] = (color >> 16 & 255) / 255f; v[size++] = (color >> 8 & 255) / 255f; v[size++] = (color & 255) / 255f;
        }
        public int count() { return size / STRIDE; }
    }
    /** skin/kain/kakiKiri/kakiKanan dipisah supaya pola baju dan ayunan kaki bisa diatur. */
    public static final class Model { public final Mesh upper = new Mesh(), cloth = new Mesh(), legL = new Mesh(), legR = new Mesh(); }

    public static final float HIP = .92f;
    static final int SKIN = 0xe8b48a, DARK = 0x1b1e26, HAIR = 0x2b1a12, METAL = 0x8a93a3;

    public static final class Style {
        public int shirt = 0x2f6fed, pants = 0x333a48, accent = 0xffc107, team = 0x2f6fed, hat;
        /** 0 = manusia, 1 = zombie, 2 = bos zombie. */
        public int zombie;
        public boolean crouch, armsDown;
        /** Bagian yang di-spin sendiri; -1 = bawaan. hat -1 = tanpa topi. */
        public int hairStyle = -1, hairColor = HAIR, hatColor = -1, pantsStyle, shoeStyle = -1, shoeColor = DARK,
                face = -1, faceColor = DARK, bag = 0, bagColor = DARK, glove = DARK;
        /** Posisi tangan saat emot, atau null. */
        public Emote.Pose pose;
    }
    /** Pakaian lengkap: baju menentukan gaya dasar, bagian lain menimpa. */
    public static Style style(int baju, int[] look) {
        Style s = new Style();
        int[] o = Data.outfit(baju);
        s.pants = o[0]; s.hat = o[1]; s.accent = o[2];
        for (int part = 0; part < Data.PARTS; part++) {
            int id = look[part];
            if (id < 0) continue;
            Data.Skin item = Data.SKINS[id];
            int color = item.color & 0xffffff;
            switch (Data.HAIR + part) {
                case Data.HAIR: s.hairStyle = item.style; s.hairColor = color; if (look[1] < 0) s.hat = -1; break;
                case Data.HAT: s.hat = item.style; s.hatColor = color; break;
                case Data.PANTS: s.pants = color; s.pantsStyle = item.style; break;
                case Data.SHOES: s.shoeStyle = item.style; s.shoeColor = color; break;
                case Data.FACE: s.face = item.style; s.faceColor = color; break;
                case Data.BAG: s.bag = item.style; s.bagColor = color; break;
                default: s.glove = color;
            }
        }
        return s;
    }

    public static Model build(Style s) {
        Model m = new Model();
        int skin = s.zombie == 0 ? SKIN : s.zombie == 1 ? 0x8fbf66 : 0x6f9a48;
        int shade = mix(skin, 0x000000, .18f), pants = s.zombie == 0 ? s.pants : 0x3a342b;
        int shirt = s.zombie == 0 ? s.shirt : s.zombie == 1 ? 0x5a5244 : 0x551524;

        legs(m.legL, -1, s, pants);
        legs(m.legR, 1, s, pants);

        Mesh u = m.upper, c = m.cloth;
        // pinggul, badan, leher
        loft(u, pants, .8f, 14, new float[][]{{0, .84f, 0, .12f, .09f}, {0, .9f, 0, .215f, .135f}, {0, 1f, 0, .2f, .13f}});
        loft(c, shirt, .8f, 16, new float[][]{{0, .97f, 0, .195f, .125f}, {0, 1.08f, 0, .19f, .122f}, {0, 1.22f, -.005f, .245f, .148f},
                {0, 1.34f, -.005f, .285f, .155f}, {0, 1.43f, 0, .265f, .135f}, {0, 1.49f, 0, .13f, .09f}, {0, 1.5f, 0, .01f, .01f}});
        loft(u, shade, 1, 10, new float[][]{{0, 1.45f, 0, .075f, .075f}, {0, 1.58f, 0, .068f, .068f}});
        loft(u, DARK, .7f, 16, new float[][]{{0, .965f, 0, .205f, .135f}, {0, 1.02f, 0, .205f, .135f}});
        ball(u, s.accent, 0, .993f, -.137f, .04f, .03f, .012f);

        if (s.zombie == 0) { // rompi, tali, kantong, ransel
            int vest = mix(pants, 0x10131a, .55f);
            loft(u, vest, .65f, 16, new float[][]{{0, 1.06f, -.004f, .195f, .134f}, {0, 1.12f, -.006f, .205f, .148f}, {0, 1.24f, -.008f, .235f, .168f}, {0, 1.33f, -.008f, .215f, .17f}, {0, 1.37f, 0, .17f, .14f}});
            for (int x = -1; x <= 1; x += 2) {
                tube(u, vest, .7f, 8, new float[]{x * .13f, 1.33f, -.15f}, .042f, new float[]{x * .15f, 1.47f, -.07f}, .04f, new float[]{x * .15f, 1.475f, .08f}, .04f, new float[]{x * .13f, 1.33f, .15f}, .042f);
                box(u, mix(vest, 0xffffff, .1f), x * .09f, 1.12f, -.162f, .065f, .06f, .035f);
            }
            box(u, s.accent, 0, 1.27f, -.178f, .09f, .018f, .008f);
            bag(u, s);
        } else { // baju robek dan luka
            box(u, 0x7a1f1f, .08f, 1.2f, -.15f, .06f, .09f, .012f);
            box(u, shade, -.11f, 1.3f, -.147f, .05f, .05f, .012f);
        }

        for (int x = -1; x <= 1; x += 2) {
            float[] shoulder = {x * .28f, 1.39f, 0}, elbow, hand;
            if (s.pose != null) { elbow = x > 0 ? s.pose.er : s.pose.el; hand = x > 0 ? s.pose.hr : s.pose.hl; }
            else if (s.zombie > 0) { elbow = new float[]{x * .34f, 1.33f, -.24f}; hand = new float[]{x * .28f, 1.33f, -.62f}; }
            else if (s.armsDown) { elbow = new float[]{x * .36f, 1.1f, .01f}; hand = new float[]{x * .38f, .84f, -.03f}; }
            else if (x > 0) { elbow = new float[]{.4f, 1.13f, -.07f}; hand = new float[]{.34f, 1.11f, -.42f}; }
            else { elbow = new float[]{-.2f, 1.09f, -.3f}; hand = new float[]{.27f, 1.14f, -.68f}; }
            ball(c, shirt, shoulder[0], shoulder[1] - .01f, shoulder[2], .105f, .1f, .105f);
            float[] sleeve = between(shoulder, elbow, .85f);
            tube(c, shirt, 1, 10, shoulder, .095f, between(shoulder, elbow, .45f), .083f, sleeve, .072f);
            tube(u, skin, 1, 10, sleeve, .064f, elbow, .062f, between(elbow, hand, .3f), .064f, hand, .042f);
            ball(u, s.zombie > 0 ? shade : s.glove, hand[0], hand[1], hand[2], .062f, .058f, .07f);
            tube(u, s.team, 1, 10, between(shoulder, elbow, .35f), .09f, between(shoulder, elbow, .55f), .086f);
        }
        head(u, s, skin, shade);
        return m;
    }

    private static void legs(Mesh m, int side, Style s, int pants) {
        float x = side * .115f;
        float[] hip = {x, HIP, 0}, knee, ankle;
        if (s.crouch) { // satu lutut maju, satu menumpu; badan turun .42
            hip = new float[]{x, .52f, .03f};
            knee = side < 0 ? new float[]{x * 1.4f, .46f, -.38f} : new float[]{x * 1.4f, .12f, -.1f};
            ankle = side < 0 ? new float[]{x * 1.4f, .1f, -.3f} : new float[]{x * 1.3f, .14f, .36f};
        } else {
            knee = new float[]{side * .135f, .52f, -.015f};
            ankle = new float[]{side * .15f, .13f, .01f};
        }
        tube(m, pants, 1, 12, hip, .115f, between(hip, knee, .4f), .108f, knee, .08f);
        ball(m, pants, knee[0], knee[1], knee[2], .082f, .082f, .082f);
        int shin = s.zombie == 0 && s.pantsStyle == 1 ? SKIN : pants; // celana pendek
        tube(m, shin, 1, 12, knee, .08f, between(knee, ankle, .35f), .087f, ankle, .062f);
        if (s.zombie == 0 && s.pantsStyle == 0) box(m, DARK, knee[0], knee[1], knee[2] - .075f, .055f, .06f, .025f);
        if (s.zombie == 0 && s.pantsStyle == 1) tube(m, pants, 1, 12, between(hip, knee, .7f), .11f, between(hip, knee, 1f), .095f);
        if (s.zombie == 0 && s.pantsStyle == 2) { // kantong cargo
            float[] mid = between(hip, knee, .62f);
            box(m, mix(pants, 0x000000, .25f), mid[0] + side * .1f, mid[1], mid[2], .028f, .085f, .065f);
        }
        if (s.zombie == 0 && s.pantsStyle == 3) // garis samping
            tube(m, 0xf4f4f4, 1, 6, new float[]{hip[0] + side * .115f, hip[1], hip[2]}, .016f, new float[]{knee[0] + side * .082f, knee[1], knee[2]}, .016f, new float[]{ankle[0] + side * .064f, ankle[1], ankle[2]}, .014f);
        // sepatu bot: batang, telapak membulat, sol
        float ax = ankle[0], az = ankle[2], base = Math.max(0, ankle[1] - .13f);
        boolean sneaker = s.shoeStyle == 1 || s.shoeStyle == 2;
        int shoe = s.shoeColor;
        tube(m, shoe, 1, 12, new float[]{ax, base + (sneaker ? .12f : .19f), az}, .078f, new float[]{ax, base + .07f, az}, .082f);
        loft(m, shoe, .8f, 12, new float[][]{{ax, base + .02f, az - .045f, .09f, .15f}, {ax, base + .07f, az - .042f, .09f, .145f}, {ax, base + .115f, az - .02f, .072f, .11f}, {ax, base + .14f, az, .02f, .03f}});
        loft(m, s.shoeStyle < 0 ? s.accent : sneaker ? (s.shoeStyle == 2 ? mix(shoe, 0xffffff, .6f) : 0xf4f4f4) : mix(shoe, 0x000000, .4f), .7f, 12, new float[][]{{ax, base, az - .045f, .088f, .148f}, {ax, base + .028f, az - .045f, .096f, .158f}});
    }

    private static void head(Mesh u, Style s, int skin, int shade) {
        // kepala: dagu lebih ramping, dahi bulat
        loft(u, skin, .92f, 18, new float[][]{{0, 1.525f, -.04f, .01f, .01f}, {0, 1.54f, -.028f, .07f, .085f}, {0, 1.575f, -.012f, .118f, .128f},
                {0, 1.64f, 0, .152f, .155f}, {0, 1.72f, 0, .163f, .168f}, {0, 1.8f, .004f, .154f, .162f}, {0, 1.86f, .006f, .12f, .128f}, {0, 1.89f, .006f, .065f, .07f}, {0, 1.9f, .006f, .005f, .005f}});
        boolean mask = s.zombie == 0 && (s.hat == 3 || s.face == 1 || s.face == 3);
        for (int x = -1; x <= 1; x += 2) {
            ball(u, shade, x * .163f, 1.69f, .01f, .022f, .048f, .035f); // telinga
            ball(u, s.zombie > 0 ? 0xff2020 : 0xf4f4f4, x * .056f, 1.707f, -.152f, .031f, .02f, .014f);
            if (s.zombie == 0) ball(u, 0x2a1c14, x * .054f, 1.706f, -.165f, .014f, .016f, .007f);
            tube(u, HAIR, 1, 6, new float[]{x * .022f, 1.742f, -.168f}, .009f, new float[]{x * .062f, 1.752f, -.163f}, .012f, new float[]{x * .1f, 1.741f, -.143f}, .006f);
        }
        if (!mask) {
            tube(u, shade, 1, 8, new float[]{0, 1.71f, -.162f}, .012f, new float[]{0, 1.655f, -.19f}, .024f);
            ball(u, s.zombie > 0 ? 0x2a0a0a : 0xa8524a, 0, 1.6f, -.146f, .045f, s.zombie > 0 ? .024f : .01f, .012f);
        }
        if (s.zombie > 0) {
            ball(u, 0x23301a, 0, 1.775f, .02f, .172f, .12f, .172f, .2f, 1);
            if (s.zombie == 2) { loft(u, 0x111111, 1, 16, new float[][]{{0, 1.84f, 0, .23f, .23f}, {0, 1.87f, 0, .23f, .23f}, {0, 1.875f, 0, .12f, .12f}, {0, 2.04f, 0, .12f, .12f}, {0, 2.045f, 0, .005f, .005f}}); }
            return;
        }
        int hat = s.hat, main = s.hatColor >= 0 ? s.hatColor : hat == 4 ? s.pants : s.accent, band = s.hatColor >= 0 ? mix(s.hatColor, 0, .35f) : s.accent;
        // topi tertutup menyembunyikan volume rambut di atas, ekor dan rambut panjang tetap terlihat
        boolean covered = hat == 0 || hat == 1 || hat == 4 || hat == 6;
        if (hat != 3) hair(u, s.hairStyle >= 0 ? s.hairStyle : hat == 2 ? 1 : 0, s.hairColor, covered);
        switch (hat) {
            case 1: // helm tempur
                ball(u, main, 0, 1.775f, .012f, .2f, .15f, .205f, .08f, 1);
                tube(u, mix(main, 0, .35f), 1, 8, new float[]{-.185f, 1.78f, -.02f}, .02f, new float[]{-.1f, 1.787f, -.17f}, .018f, new float[]{0, 1.79f, -.2f}, .018f, new float[]{.1f, 1.787f, -.17f}, .018f, new float[]{.185f, 1.78f, -.02f}, .02f);
                for (int x = -1; x <= 1; x += 2) ball(u, DARK, x * .175f, 1.69f, .01f, .04f, .07f, .062f);
                break;
            case 2: // ikat kepala
                loft(u, main, .92f, 18, new float[][]{{0, 1.775f, .004f, .17f, .178f}, {0, 1.82f, .006f, .163f, .17f}});
                for (int x = -1; x <= 1; x += 2) tube(u, main, 1, 6, new float[]{x * .02f, 1.8f, .17f}, .018f, new float[]{x * .07f, 1.68f, .23f}, .012f);
                break;
            case 3: { // tudung dan masker
                int cloth = s.hatColor >= 0 ? s.hatColor : s.pants;
                ball(u, cloth, 0, 1.73f, .045f, .2f, .2f, .19f, -.45f, 1);
                ball(u, cloth, 0, 1.73f, .01f, .192f, .2f, .19f, .42f, 1);
                if (s.face < 0) mask(u, s.accent);
                break;
            }
            case 4: // topi fedora
                loft(u, main, 1, 20, new float[][]{{0, 1.805f, 0, .17f, .175f}, {0, 1.812f, 0, .29f, .29f}, {0, 1.83f, 0, .28f, .28f}, {0, 1.835f, 0, .16f, .165f}, {0, 1.96f, 0, .13f, .14f}, {0, 1.985f, 0, .005f, .005f}});
                loft(u, band, 1, 20, new float[][]{{0, 1.832f, 0, .166f, .172f}, {0, 1.875f, 0, .156f, .163f}});
                break;
            case 5: // mahkota
                loft(u, main, 1, 20, new float[][]{{0, 1.84f, .004f, .15f, .157f}, {0, 1.91f, .004f, .165f, .172f}});
                for (int k = 0; k < 6; k++) {
                    float a = k * 1.0472f, px = (float) Math.sin(a) * .158f, pz = -(float) Math.cos(a) * .164f;
                    tube(u, main, 1, 7, new float[]{px, 1.9f, pz}, .038f, new float[]{px * 1.1f, 2.02f, pz * 1.1f}, .003f);
                }
                ball(u, 0xe53935, 0, 1.875f, -.165f, .026f, .026f, .014f);
                break;
            case 6: // kupluk
                ball(u, main, 0, 1.775f, .012f, .178f, .17f, .186f, 0, 1);
                loft(u, mix(main, 0xffffff, .2f), 1, 18, new float[][]{{0, 1.765f, .012f, .182f, .19f}, {0, 1.81f, .012f, .18f, .188f}});
                ball(u, mix(main, 0xffffff, .35f), 0, 1.95f, .012f, .045f, .04f, .045f);
                break;
            case 7: // tanduk
                for (int x = -1; x <= 1; x += 2) tube(u, main, 1, 9, new float[]{x * .1f, 1.84f, -.06f}, .045f, new float[]{x * .2f, 1.93f, -.08f}, .03f, new float[]{x * .19f, 2.05f, -.12f}, .003f);
                break;
            case 0: // topi bisbol
                ball(u, main, 0, 1.79f, .004f, .182f, .13f, .19f, 0, 1);
                loft(u, mix(main, 0, .25f), 1, 14, new float[][]{{0, 1.79f, -.17f, .11f, .1f}, {0, 1.805f, -.17f, .11f, .1f}, {0, 1.806f, -.17f, .005f, .005f}});
                ball(u, s.team, 0, 1.845f, -.165f, .035f, .025f, .012f);
                break;
        }
        switch (s.face) {
            case 0: // kacamata
                for (int x = -1; x <= 1; x += 2) {
                    ball(u, s.faceColor, x * .058f, 1.708f, -.172f, .05f, .032f, .012f);
                    tube(u, s.faceColor, 1, 6, new float[]{x * .1f, 1.715f, -.165f}, .008f, new float[]{x * .17f, 1.71f, -.02f}, .008f);
                }
                box(u, s.faceColor, 0, 1.718f, -.178f, .02f, .006f, .004f);
                break;
            case 1: mask(u, s.faceColor); break;
            case 2: // visor
                tube(u, s.faceColor, 1, 8, new float[]{-.16f, 1.708f, -.07f}, .03f, new float[]{-.09f, 1.708f, -.165f}, .034f, new float[]{0, 1.708f, -.182f}, .034f, new float[]{.09f, 1.708f, -.165f}, .034f, new float[]{.16f, 1.708f, -.07f}, .03f);
                break;
            case 3: // masker tengkorak
                mask(u, s.faceColor);
                for (int x = -1; x <= 1; x += 2) ball(u, DARK, x * .04f, 1.63f, -.175f, .022f, .018f, .01f);
                for (int k = -2; k <= 2; k++) box(u, DARK, k * .028f, 1.575f, -.158f, .006f, .018f, .008f);
                break;
            case 4: // kumis dan jenggot
                for (int x = -1; x <= 1; x += 2) tube(u, s.faceColor, 1, 6, new float[]{0, 1.628f, -.172f}, .018f, new float[]{x * .08f, 1.6f, -.15f}, .006f);
                ball(u, s.faceColor, 0, 1.55f, -.09f, .1f, .055f, .08f);
                break;
            default: break;
        }
    }
    private static void mask(Mesh u, int color) {
        loft(u, color, .85f, 16, new float[][]{{0, 1.53f, -.025f, .09f, .11f}, {0, 1.575f, -.015f, .132f, .146f}, {0, 1.645f, -.004f, .16f, .167f}, {0, 1.675f, -.003f, .166f, .172f}});
    }
    /** 0 cepak, 1 jabrik, 2 mohawk, 3 kuncir, 4 panjang, 5 kribo, 6 sanggul. */
    private static void hair(Mesh u, int style, int color, boolean covered) {
        if (style == 2) { // mohawk: samping tipis
            if (!covered) for (int k = 0; k < 7; k++) {
                float a = -1f + k * .38f, y = 1.73f + (float) Math.cos(a) * .15f, z = (float) Math.sin(a) * .16f;
                tube(u, color, 1, 7, new float[]{0, y, z}, .045f, new float[]{0, y + (float) Math.cos(a) * .14f, z + (float) Math.sin(a) * .14f}, .004f);
            }
            return;
        }
        ball(u, color, 0, covered ? 1.75f : 1.772f, covered ? .03f : .018f, .176f, covered ? .125f : .158f, .186f, covered ? -.25f : -.02f, 1);
        ball(u, color, 0, 1.73f, .05f, .172f, .15f, .158f, -.35f, covered ? .4f : .7f); // tengkuk
        if (style == 3) { // kuncir
            ball(u, color, 0, 1.79f, .19f, .055f, .055f, .055f);
            tube(u, color, 1, 9, new float[]{0, 1.79f, .2f}, .05f, new float[]{0, 1.66f, .29f}, .058f, new float[]{0, 1.45f, .29f}, .008f);
        } else if (style == 4) { // panjang
            loft(u, color, .7f, 16, new float[][]{{0, 1.4f, .14f, .13f, .03f}, {0, 1.55f, .13f, .175f, .06f}, {0, 1.7f, .09f, .18f, .11f}, {0, 1.82f, .05f, .165f, .14f}});
            for (int x = -1; x <= 1; x += 2) tube(u, color, 1, 8, new float[]{x * .165f, 1.8f, 0}, .04f, new float[]{x * .185f, 1.66f, .02f}, .045f, new float[]{x * .16f, 1.5f, .04f}, .01f);
        }
        if (covered) return;
        if (style == 1) for (int k = 0; k < 9; k++) {
            float a = k * .7f, r = k == 8 ? 0 : .1f;
            float px = (float) Math.sin(a) * r, pz = (float) Math.cos(a) * r;
            tube(u, color, 1, 7, new float[]{px, 1.86f, pz}, .06f, new float[]{px * 1.5f, 1.97f - r * .4f, pz * 1.5f + .05f}, .004f);
        } else if (style == 5) ball(u, color, 0, 1.87f, .05f, .25f, .19f, .23f, -.35f, 1);
        else if (style == 6) ball(u, color, 0, 1.94f, .05f, .085f, .075f, .085f);
    }
    /** 0 ransel, 1 sayap, 2 pedang kembar, 3 jetpack. */
    private static void bag(Mesh u, Style s) {
        int c = s.bagColor;
        if (s.bag == 1) {
            for (int x = -1; x <= 1; x += 2) for (int k = 0; k < 4; k++)
                tube(u, mix(c, 0xffffff, k * .12f), .5f, 8, new float[]{x * .06f, 1.32f - k * .04f, .18f}, .035f,
                        new float[]{x * (.36f - k * .02f), 1.55f - k * .2f, .27f}, .05f, new float[]{x * (.68f - k * .1f), 1.66f - k * .34f, .3f}, .004f);
        } else if (s.bag == 2) {
            for (int x = -1; x <= 1; x += 2) {
                tube(u, c, .5f, 8, new float[]{x * -.2f, .95f, .2f}, .022f, new float[]{x * .17f, 1.5f, .2f}, .022f);
                tube(u, 0x1b1e26, 1, 8, new float[]{x * .17f, 1.5f, .2f}, .026f, new float[]{x * .27f, 1.65f, .2f}, .026f);
                box(u, 0xffc107, x * .17f, 1.5f, .2f, .045f, .02f, .03f);
            }
        } else if (s.bag == 3) {
            box(u, c, 0, 1.24f, .19f, .13f, .14f, .06f);
            for (int x = -1; x <= 1; x += 2) {
                tube(u, mix(c, 0xffffff, .25f), 1, 12, new float[]{x * .11f, 1.43f, .28f}, .03f, new float[]{x * .11f, 1.36f, .28f}, .075f, new float[]{x * .11f, 1.07f, .28f}, .075f);
                tube(u, 0xff7a00, 1, 10, new float[]{x * .11f, 1.06f, .28f}, .055f, new float[]{x * .11f, .9f, .28f}, .004f);
            }
        } else {
            box(u, c, 0, 1.23f, .2f, .17f, .19f, .085f);
            box(u, mix(c, s.accent, .35f), 0, 1.16f, .29f, .11f, .08f, .03f);
            box(u, s.team, 0, 1.33f, .285f, .09f, .045f, .012f);
        }
    }

    // ---------- bentuk dasar ----------
    static float[] between(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }
    static int mix(int a, int b, float t) {
        int r = 0;
        for (int k = 0; k <= 16; k += 8) r |= (int) (((a >> k) & 255) * (1 - t) + ((b >> k) & 255) * t) << k;
        return r;
    }
    /** Cincin mendatar berurutan {x,y,z, jariX, jariZ}. square < 1 membuat penampang agak kotak membulat. */
    static void loft(Mesh m, int color, float square, int seg, float[][] rings) {
        float[][][] grid = new float[rings.length][seg][];
        float[][] center = new float[rings.length][];
        for (int i = 0; i < rings.length; i++) {
            float[] r = rings[i];
            center[i] = new float[]{r[0], r[1], r[2]};
            for (int k = 0; k < seg; k++) {
                double a = k * 2 * Math.PI / seg;
                grid[i][k] = new float[]{r[0] + r[3] * power(Math.cos(a), square), r[1], r[2] + r[4] * power(Math.sin(a), square)};
            }
        }
        surface(m, color, grid, center);
    }
    private static float power(double v, float e) { return (float) (Math.signum(v) * Math.pow(Math.abs(v), e)); }
    /** Tabung membulat lewat titik-titik: titik, jari-jari, titik, jari-jari, ... */
    static void tube(Mesh m, int color, float square, int seg, Object... path) {
        int n = path.length / 2;
        float[][] at = new float[n][];
        float[] radius = new float[n];
        for (int i = 0; i < n; i++) { at[i] = (float[]) path[i * 2]; radius[i] = (Float) path[i * 2 + 1]; }
        float[][][] grid = new float[n + 2][seg][];
        float[][] center = new float[n + 2][];
        for (int i = 0; i < n; i++) {
            float[] dir = unit(sub(at[Math.min(n - 1, i + 1)], at[Math.max(0, i - 1)]));
            float[] side = unit(cross(dir, Math.abs(dir[1]) > .9f ? new float[]{0, 0, 1} : new float[]{0, 1, 0})), up = cross(side, dir);
            center[i + 1] = at[i];
            for (int k = 0; k < seg; k++) {
                double a = k * 2 * Math.PI / seg;
                float c = power(Math.cos(a), square) * radius[i], s = power(Math.sin(a), square) * radius[i];
                grid[i + 1][k] = new float[]{at[i][0] + side[0] * c + up[0] * s, at[i][1] + side[1] * c + up[1] * s, at[i][2] + side[2] * c + up[2] * s};
            }
        }
        // tutup ujung membulat
        float[] head = unit(sub(at[0], at[1])), tail = unit(sub(at[n - 1], at[n - 2]));
        center[0] = along(at[0], head, radius[0] * .55f);
        center[n + 1] = along(at[n - 1], tail, radius[n - 1] * .55f);
        for (int k = 0; k < seg; k++) { grid[0][k] = center[0]; grid[n + 1][k] = center[n + 1]; }
        surface(m, color, grid, center);
    }
    private static void surface(Mesh m, int color, float[][][] grid, float[][] center) {
        int rows = grid.length, seg = grid[0].length;
        float[][][] normal = new float[rows][seg][];
        for (int i = 0; i < rows; i++)
            for (int k = 0; k < seg; k++) {
                float[] around = sub(grid[i][(k + 1) % seg], grid[i][(k + seg - 1) % seg]);
                float[] up = sub(grid[Math.min(rows - 1, i + 1)][k], grid[Math.max(0, i - 1)][k]);
                float[] n = cross(up, around), out = sub(grid[i][k], center[i]);
                float length = dot(n, n), away = dot(out, out);
                if (away < 1e-7f) n = sub(center[i], center[i == 0 ? 1 : i - 1]); // ujung
                else if (length < 1e-12f) n = out;
                else if (dot(n, out) < 0) n = new float[]{-n[0], -n[1], -n[2]};
                normal[i][k] = unit(n);
            }
        for (int i = 0; i + 1 < rows; i++)
            for (int k = 0; k < seg; k++) {
                int j = (k + 1) % seg;
                m.vertex(grid[i][k], normal[i][k], color); m.vertex(grid[i][j], normal[i][j], color); m.vertex(grid[i + 1][j], normal[i + 1][j], color);
                m.vertex(grid[i][k], normal[i][k], color); m.vertex(grid[i + 1][j], normal[i + 1][j], color); m.vertex(grid[i + 1][k], normal[i + 1][k], color);
            }
    }
    /** Bola lonjong; from..to adalah bagian lintang (-1 bawah, 1 atas). */
    static void ball(Mesh m, int color, float x, float y, float z, float rx, float ry, float rz, float from, float to) {
        int rows = 7, seg = rx > .1f ? 18 : 10;
        float[][] rings = new float[rows][];
        double a = Math.asin(from), b = Math.asin(to);
        for (int i = 0; i < rows; i++) {
            double lat = a + (b - a) * i / (rows - 1);
            float c = Math.max(.001f, (float) Math.cos(lat));
            rings[i] = new float[]{x, y + ry * (float) Math.sin(lat), z, rx * c, rz * c};
        }
        loft(m, color, 1, seg, rings);
    }
    static void ball(Mesh m, int color, float x, float y, float z, float rx, float ry, float rz) { ball(m, color, x, y, z, rx, ry, rz, -1, 1); }
    /** Kotak bersudut tumpul; w,h,d adalah setengah ukuran. */
    static void box(Mesh m, int color, float x, float y, float z, float w, float h, float d) {
        loft(m, color, .45f, 12, new float[][]{{x, y - h, z, .001f, .001f}, {x, y - h * .96f, z, w * .8f, d * .8f}, {x, y - h * .7f, z, w, d},
                {x, y + h * .7f, z, w, d}, {x, y + h * .96f, z, w * .8f, d * .8f}, {x, y + h, z, .001f, .001f}});
    }
    private static float[] along(float[] p, float[] d, float t) { return new float[]{p[0] + d[0] * t, p[1] + d[1] * t, p[2] + d[2] * t}; }
    private static float[] sub(float[] a, float[] b) { return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static float[] cross(float[] a, float[] b) { return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    private static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static float[] unit(float[] a) {
        float l = (float) Math.sqrt(dot(a, a));
        return l < 1e-9f ? new float[]{0, 1, 0} : new float[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
