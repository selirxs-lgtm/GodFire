package com.godfire.game;

/** Gerakan emot: posisi tangan, ayunan kaki, dan putaran badan pada detik ke-t. */
public final class Emote {
    public static final class Pose {
        /** Siku dan tangan kanan/kiri dalam koordinat badan (kanan = x positif, depan = -z). */
        public float[] er = {.36f, 1.1f, .01f}, hr = {.38f, .84f, -.03f}, el = {-.36f, 1.1f, .01f}, hl = {-.38f, .84f, -.03f};
        /** Ayunan kaki (radian, positif = ke depan). */
        public float legL, legR;
        /** Naik-turun, putaran badan, goyang samping, dan condong (negatif = ke depan). */
        public float lift, yaw, sway, lean;
        /** true = seluruh badan ikut berputar (salto, push up), bukan cuma bagian atas. */
        public boolean flip;
    }
    private static float sin(float v) { return (float) Math.sin(v); }
    private static float[] at(float x, float y, float z) { return new float[]{x, y, z}; }

    public static Pose pose(int anim, float t) {
        Pose p = new Pose();
        float beat = sin(t * 8);
        switch (anim) {
            case 0: // joget
                p.er = at(.45f, 1.42f, -.05f); p.hr = at(.42f, 1.55f + beat * .2f, -.2f);
                p.el = at(-.45f, 1.42f, -.05f); p.hl = at(-.42f, 1.55f - beat * .2f, -.2f);
                p.sway = beat * .12f; p.lift = Math.abs(beat) * .08f; p.legL = beat * .25f; p.legR = -beat * .25f;
                break;
            case 1: // lompat putar
                p.er = at(.55f, 1.38f, 0); p.hr = at(.82f, 1.45f, 0); p.el = at(-.55f, 1.38f, 0); p.hl = at(-.82f, 1.45f, 0);
                p.lift = Math.abs(sin(t * 5.2f)) * .38f; p.yaw = t * 5.2f;
                break;
            case 2: // lambai
                p.er = at(.52f, 1.45f, -.05f); p.hr = at(.55f + sin(t * 10) * .14f, 1.82f, -.08f);
                break;
            case 3: // hormat
                p.er = at(.55f, 1.46f, -.06f); p.hr = at(.17f, 1.76f, -.19f);
                break;
            case 4: { // tepuk tangan
                float open = Math.abs(sin(t * 11)) * .17f;
                p.er = at(.34f, 1.16f, -.18f); p.hr = at(.04f + open, 1.3f, -.42f);
                p.el = at(-.34f, 1.16f, -.18f); p.hl = at(-.04f - open, 1.3f, -.42f);
                break;
            }
            case 5: // dab
                p.er = at(.52f, 1.5f, -.02f); p.hr = at(.82f, 1.7f, .02f);
                p.el = at(-.1f, 1.45f, -.32f); p.hl = at(.2f, 1.66f, -.24f);
                p.sway = -.08f * Math.min(1, t * 4); p.lean = -.12f * Math.min(1, t * 4);
                break;
            case 6: { // push up
                float press = Math.abs(sin(t * 4));
                p.flip = true; p.lean = -1.45f; p.lift = -.72f + press * .24f;
                p.er = at(.42f, 1.34f, -.14f - press * .1f); p.hr = at(.33f, 1.4f, -.28f - press * .24f);
                p.el = at(-.42f, 1.34f, -.14f - press * .1f); p.hl = at(-.33f, 1.4f, -.28f - press * .24f);
                break;
            }
            case 7: { // salto
                float k = t % 1.6f, spin = Math.min(1, k / 1f);
                p.flip = true; p.lean = -spin * 6.2832f; p.lift = sin(spin * 3.1416f) * 1f;
                p.er = at(.36f, 1.2f, -.2f); p.hr = at(.22f, .98f, -.3f); p.el = at(-.36f, 1.2f, -.2f); p.hl = at(-.22f, .98f, -.3f);
                p.legL = p.legR = sin(spin * 3.1416f) * 1.3f;
                break;
            }
            case 8: { // kayang
                float go = Math.min(1, t * 2);
                p.lean = .75f * go + sin(t * 6) * .12f; p.sway = sin(t * 6) * .08f;
                p.er = at(.4f, 1.6f, .06f); p.hr = at(.34f, 1.92f, .14f); p.el = at(-.4f, 1.6f, .06f); p.hl = at(-.34f, 1.92f, .14f);
                p.legL = .12f * go; p.legR = -.12f * go;
                break;
            }
            case 9: { // robot: gerakan patah-patah
                int step = (int) (t * 3) % 4;
                p.er = at(.5f, 1.38f, -.02f); p.hr = step % 2 == 0 ? at(.52f, 1.68f, -.04f) : at(.52f, 1.12f, -.1f);
                p.el = at(-.5f, 1.38f, -.02f); p.hl = step % 2 == 0 ? at(-.52f, 1.12f, -.1f) : at(-.52f, 1.68f, -.04f);
                p.yaw = step == 1 ? .35f : step == 3 ? -.35f : 0;
                break;
            }
            case 10: // duduk santai
                p.lift = -.66f; p.legL = 1.5f; p.legR = 1.42f; p.lean = .16f + sin(t * 2) * .03f;
                p.er = at(.34f, 1.12f, .16f); p.hr = at(.36f, .9f, .26f); p.el = at(-.3f, 1.14f, -.16f); p.hl = at(-.16f, 1.06f, -.4f);
                break;
            case 11: { // tari ayam
                float flap = Math.abs(sin(t * 9)) * .2f;
                p.er = at(.46f + flap, 1.2f + flap, 0); p.hr = at(.22f, 1.3f, -.16f);
                p.el = at(-.46f - flap, 1.2f + flap, 0); p.hl = at(-.22f, 1.3f, -.16f);
                p.lift = -.06f + Math.abs(sin(t * 9)) * .06f; p.yaw = sin(t * 4.5f) * .4f; p.lean = -.15f;
                break;
            }
            case 12: { // membungkuk
                float go = sin(Math.min(3.1416f, (t % 2f) * 1.6f));
                p.lean = -1f * go;
                p.er = at(.28f, 1.1f, -.1f); p.hr = at(.1f, 1f, -.24f); p.el = at(-.28f, 1.1f, -.1f); p.hl = at(-.1f, 1f, -.24f);
                break;
            }
            case 13: // angkat menang
                p.er = at(.48f, 1.64f, -.02f); p.hr = at(.6f, 1.98f + beat * .05f, -.04f);
                p.el = at(-.48f, 1.64f, -.02f); p.hl = at(-.6f, 1.98f - beat * .05f, -.04f);
                p.lift = Math.abs(sin(t * 6)) * .18f;
                break;
            case 14: { // goyang kuda
                float b = sin(t * 12);
                p.er = at(.3f, 1.2f, -.22f); p.hr = at(-.08f, 1.18f + b * .08f, -.48f);
                p.el = at(-.3f, 1.14f, -.22f); p.hl = at(.08f, 1.1f + b * .08f, -.46f);
                p.lift = Math.abs(b) * .1f; p.legL = Math.max(0, sin(t * 6)) * .7f; p.legR = Math.max(0, -sin(t * 6)) * .7f;
                break;
            }
            default: // pamer otot
                p.er = at(.56f, 1.4f, -.02f); p.hr = at(.4f, 1.72f + beat * .03f, -.06f);
                p.el = at(-.56f, 1.4f, -.02f); p.hl = at(-.4f, 1.72f - beat * .03f, -.06f);
                p.yaw = sin(t * 2) * .5f;
        }
        return p;
    }
}
