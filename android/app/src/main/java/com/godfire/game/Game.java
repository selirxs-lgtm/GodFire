package com.godfire.game;

import java.util.*;

/**
 * Satu pertandingan. Host (atau main offline) menghitung semuanya; klien hanya
 * menggerakkan karakternya sendiri dan menerima keadaan dari host.
 */
public final class Game {
    public static final int BUY = 0, PLAY = 1, ROUND_OVER = 2, DONE = 3;
    public static final float BUY_TIME = 10, ROUND_TIME = 100, BR_TIME = 420;

    public static final class Loot { public int id, kind; public float x, z; Loot(int id, int kind, float x, float z) { this.id = id; this.kind = kind; this.x = x; this.z = z; } }
    public static final class Tracer { public float[] a, b; public float life = .08f; }
    /** Efek untuk suara dan layar. */
    public interface Fx { void sound(int kind, float volume); }

    public final int mode, seed;
    public final boolean host;
    public final World world;
    public Room room;
    public final List<Actor> actors = new ArrayList<>();
    public final List<Loot> loot = new ArrayList<>();
    public final List<Tracer> tracers = new ArrayList<>();
    /** Angka damage yang melayang di atas musuh. */
    public static final class Pop { public float x, y, z, amount, life, side; public boolean head; int id; }
    public static final float POP_LIFE = 1;
    public final List<Pop> pops = new ArrayList<>();
    private int popCount;
    private void pop(Actor a, float amount, boolean head) {
        for (Pop p : pops) if (p.id == a.id && p.life > POP_LIFE - .06f) { p.amount += amount; p.head |= head; return; } // pelet shotgun digabung
        Pop p = new Pop();
        p.id = a.id; p.x = a.x; p.y = a.y + (a.crouch ? 1.5f : 2.1f) * a.scale; p.z = a.z;
        p.amount = amount; p.head = head; p.life = POP_LIFE; p.side = (popCount++ % 3 - 1);
        pops.add(p);
    }
    public final LinkedList<String> feed = new LinkedList<>();
    public Actor self;
    public final int[] score = {0, 0};
    public int round = 1, phase = PLAY;
    public float phaseTime, time, zoneR;
    public String toast = "", banner = "";
    public float toastTime, hurt, hurtAngle, hitMark, kick;
    public boolean headHit;
    public Msg result;
    public boolean hostLost;
    public Fx fx = (k, v) -> { };

    // input pemain lokal
    public float moveX, moveY, sens = 1, adsSens = 1;
    public boolean fire, ads, jump, autofire = true;
    public float cool, reload, heal;
    /** Aturan custom room: Data.SNIPER_ONLY, DOUBLE_HP, LOW_GRAVITY. */
    public final int rules;
    private boolean rule(int bit) { return (rules & bit) != 0; }
    private void shape(Actor a, int wave) {
        a.shape(wave);
        if (a.kind == 0 && rule(Data.DOUBLE_HP)) a.maxHp = 200;
    }
    private boolean allowed(int item) { return !rule(Data.SNIPER_ONLY) || !Data.isGun(item) || Data.CLS[item] == Data.SNIPER; }
    /** Room khusus sniper: pistol diganti sniper, senjata lain dibuang. */
    private void arm(Actor a) {
        if (!rule(Data.SNIPER_ONLY) || a.kind >= 2) return;
        if (!allowed(a.w[0])) a.give(0, Data.SNIPER);
        for (int s = 1; s < 3; s++) if (a.w[s] >= 0 && !allowed(a.w[s])) a.give(s, -1);
        if (a.w[a.cur] < 0) a.cur = 0;
    }
    /** 0 siang, 1 senja, 2 malam hujan; sama di semua HP karena dari seed. */
    public int weather;
    /** Jumlah kill lewat kepala, untuk misi harian. */
    public int headshots;
    public boolean donKilled;
    /** Mode latihan: target bergerak yang tidak menembak, tanpa ronde dan tanpa rank. */
    public boolean training;
    private static final float[] RANGE = {8, 15, 25, 35};
    private final float[] down = new float[4];
    public void startTraining() {
        training = true; phase = PLAY;
        self.give(1, Data.ofClass(Data.AR)[0]); self.give(2, Data.SNIPER); self.cur = 1;
        int target = 0;
        for (Actor a : actors) if (a != self) {
            if (a.team != self.team && target < RANGE.length) placeTarget(a, target++);
            else { a.alive = false; a.gone = true; }
        }
    }
    private void placeTarget(Actor a, int index) {
        float[] p = world.freeSpot(rnd, self.x + (self.x < 0 ? 1 : -1) * RANGE[index], self.z, 2);
        a.x = p[0]; a.z = p[1]; a.y = 0; a.vy = 0; a.alive = true; a.hp = a.maxHp; a.armor = 0;
        a.yaw = (float) Math.atan2(a.x - self.x, a.z - self.z);
    }
    private void train(float dt) {
        int target = 0;
        for (Actor a : actors) {
            if (a == self || a.gone) continue;
            if (!a.alive) { if ((down[target] += dt) > 2) { down[target] = 0; placeTarget(a, target); } }
            else { // bolak-balik menyamping
                float side = ((int) (time / 1.6f) + target) % 2 == 0 ? 2.2f * dt : -2.2f * dt;
                world.move(a, (float) Math.cos(a.yaw) * side, -(float) Math.sin(a.yaw) * side, dt);
            }
            target++;
        }
    }

    private final Random rnd = new Random();
    private final int tier;
    private int lootId = 1;
    private float netTimer, silence, roundEndTimer;
    private final Map<String, Actor> remote = new HashMap<>();
    private final Map<String, Float> quiet = new HashMap<>();

    /** Host. humans: nama, skin senjata, skin karakter, id jaringan ("" untuk pemain lokal). */
    public Game(int mode, int seed, List<String[]> humans, int tier, boolean sameTeam, Room room) {
        this(mode, seed, humans, tier, sameTeam, room, true);
    }
    public Game(int mode, int seed, List<String[]> humans, int tier, boolean sameTeam, Room room, boolean bots) {
        this(mode, seed, humans, tier, sameTeam, room, bots, 0);
    }
    public Game(int mode, int seed, List<String[]> humans, int tier, boolean sameTeam, Room room, boolean bots, int rules) {
        this.rules = rules;
        this.noBots = !bots;
        this.mode = mode; this.seed = seed; this.tier = tier; this.host = true; this.room = room;
        world = new World(seed, Data.mapSize(mode));
        weather = Math.floorMod(seed, 3);
        List<String> names = new ArrayList<>(Arrays.asList(Data.BOT_NAMES));
        Collections.shuffle(names, rnd);
        int total = bots ? Math.max(Data.players(mode), humans.size()) : humans.size();
        int[] count = {0, 0};
        for (int i = 0; i < total; i++) {
            Actor a = new Actor();
            a.id = i;
            a.bot = i >= humans.size();
            if (a.bot) a.name = names.get(i % names.size()) + " [BOT]";
            else {
                String[] h = humans.get(i);
                a.name = h[0]; a.skinGun = Integer.parseInt(h[1]); a.skinChar = Integer.parseInt(h[2]);
                if (h.length > 4) a.skinPet = Integer.parseInt(h[4]);
                if (h.length > 5) a.look = Data.decodeLook(h[5]);
                if (!h[3].isEmpty()) remote.put(h[3], a);
            }
            if (a.bot) dressBot(a);
            a.team = mode == Data.BR ? i : mode == Data.ZOMBIE || (!a.bot && sameTeam) ? 0 : count[0] <= count[1] ? 0 : 1;
            if (mode != Data.BR) count[a.team]++;
            actors.add(a);
        }
        for (Actor a : actors) { shape(a, 1); a.hp = a.maxHp; }
        world.gravity = rule(Data.LOW_GRAVITY) ? 7 : 20;
        self = actors.get(0);
        if (mode == Data.ZOMBIE) for (int i = 0; i < Data.ZOMBIES; i++) extra(i == Data.ZOMBIES - 1 ? "Bos Zombie" : "Zombie", 1);
        if (mode == Data.BR) {
            for (Actor a : actors) spawnBr(a);
            extra("DON", actors.size()); // muncul saat tersisa 10
            for (Actor a : actors) arm(a);
            int inside = world.houses.size() * 2;
            for (int i = 0; i < 70 + inside; i++) {
                float[] p = i < inside ? world.freeSpot(rnd, world.houses.get(i / 2)[0], world.houses.get(i / 2)[1], 3)
                        : world.freeSpot(rnd, 0, 0, world.size - 2);
                float k = rnd.nextFloat();
                int cls = rule(Data.SNIPER_ONLY) ? Data.SNIPER : new int[]{Data.SMG, Data.AR, Data.AR, Data.SHOTGUN, Data.SNIPER}[rnd.nextInt(5)];
                int kind = k < .68f ? randomGun(cls) : k < .84f ? Data.MED : Data.ARMOR;
                loot.add(new Loot(lootId++, kind, p[0], p[1]));
            }
            zoneR = world.size * 1.45f;
        } else startRound();
    }

    /** Bot kadang memakai rambut, topi, dan lainnya supaya tidak seragam. */
    private void dressBot(Actor a) {
        for (int part = 0; part < Data.PARTS; part++) {
            if (rnd.nextFloat() > .35f) continue;
            List<Integer> pool = new ArrayList<>();
            for (int i = 0; i < Data.SKINS.length; i++) if (Data.SKINS[i].kind == Data.HAIR + part && Data.SKINS[i].rarity < 3) pool.add(i);
            a.look[part] = pool.get(rnd.nextInt(pool.size()));
        }
    }
    // ---------- emot ----------
    /** Mulai emot (atau -1 untuk berhenti). */
    public synchronized void emote(int skin) {
        if (skin >= 0 && (!self.alive || !Data.isKind(skin, Data.EMOTE))) return;
        setEmote(self, skin);
        if (skin >= 0) { fire = false; ads = false; }
        if (room == null) return;
        if (host) room.send(new Msg(Msg.EMOTE_FX).i(self.id, skin));
        else room.send(new Msg(Msg.EMOTE).i(skin));
    }
    private void setEmote(Actor a, int skin) { a.emote = Data.isKind(skin, Data.EMOTE) ? skin : -1; a.emoteTime = 0; }
    private void tickEmotes(float dt) {
        if (self.emote >= 0 && (!self.alive || fire || jump || moveX != 0 || moveY != 0)) emote(-1); // bergerak = batal
        for (Actor a : actors) {
            if (a.emote < 0) continue;
            a.emoteTime += dt;
            if (a.emoteTime > EMOTE_TIME || !a.alive) a.emote = -1;
        }
    }
    public static final float EMOTE_TIME = 4;

    /** Klien, dari pesan START. */
    public Game(Msg start, Room room) {
        this.room = room; this.host = false; this.tier = 0;
        mode = start.i[0] & 255; rules = start.i[0] >> 8; seed = start.i[1];
        world = new World(seed, Data.mapSize(mode));
        weather = Math.floorMod(seed, 3);
        int my = start.i[2], n = start.i[3], k = 4, f = 0;
        for (int i = 0; i < n; i++) {
            Actor a = new Actor();
            a.id = i; a.name = start.s[i];
            a.kind = Actor.kindOf(a.name); shape(a, 1); a.hp = a.maxHp; arm(a); if (a.kind > 0) a.alive = false;
            a.team = start.i[k++]; a.skinGun = start.i[k++]; a.skinChar = start.i[k++]; a.skinPet = start.i[k++];
            a.look = Data.cleanLook(start.i, k); k += Data.LOOK;
            a.x = start.f[f++]; a.z = start.f[f++]; a.yaw = start.f[f++];
            actors.add(a);
        }
        while (k + 1 < start.i.length) { loot.add(new Loot(start.i[k++], start.i[k++], start.f[f++], start.f[f++])); }
        self = actors.get(my);
        world.gravity = rule(Data.LOW_GRAVITY) ? 7 : 20;
        if (mode != Data.BR) { phase = BUY; phaseTime = BUY_TIME; self.coins = Data.ROUND_COINS[0]; }
        else zoneR = world.size * 1.45f;
    }

    public Msg startMsg(int actorIndex) {
        List<Integer> ints = new ArrayList<>(Arrays.asList(mode | rules << 8, seed, actorIndex, actors.size()));
        List<Float> floats = new ArrayList<>();
        String[] names = new String[actors.size()];
        for (Actor a : actors) {
            names[a.id] = a.name;
            Collections.addAll(ints, a.team, a.skinGun, a.skinChar, a.skinPet);
            for (int v : a.look) ints.add(v);
            Collections.addAll(floats, a.x, a.z, a.yaw);
        }
        for (Loot l : loot) { Collections.addAll(ints, l.id, l.kind); Collections.addAll(floats, l.x, l.z); }
        int[] i = new int[ints.size()]; for (int k = 0; k < i.length; k++) i[k] = ints.get(k);
        float[] f = new float[floats.size()]; for (int k = 0; k < f.length; k++) f[k] = floats.get(k);
        Msg m = new Msg(Msg.START).i(i).f(f).s(names);
        return m;
    }

    private void extra(String name, int team) {
        Actor a = new Actor();
        a.id = actors.size(); a.name = name; a.kind = Actor.kindOf(name); a.team = team; a.bot = true; a.alive = false; a.meds = 0; a.gloo = 0;
        if (a.kind == 1) { a.skinGun = 7; a.skinChar = 19; a.give(1, Data.ofClass(Data.AR)[1]); a.cur = 1; }
        a.shape(1);
        actors.add(a);
    }
    private boolean donOut;
    private void spawnDon() {
        int alive = 0; for (Actor a : actors) if (a.alive) alive++;
        if (donOut || alive > 10 || alive < 2 || time < 20) return;
        for (Actor a : actors) if (a.kind == 1) {
            float[] p = world.freeSpot(rnd, 0, 0, Math.max(8, Math.min(world.size * .6f, zoneR * .5f)));
            a.x = p[0]; a.z = p[1]; a.alive = true; a.hp = a.maxHp; a.safe = 2; donOut = true;
            say("BOS DON MUNCUL!");
        }
    }
    private int randomGun(int cls) { int[] all = Data.ofClass(cls); return all[rnd.nextInt(all.length)]; }
    private void spawnBr(Actor a) {
        float[] p = world.freeSpot(rnd, 0, 0, world.size - 2);
        for (int t = 0; t < 30; t++) {
            boolean near = false;
            for (int k = 0; k < a.id; k++) if (Math.hypot(actors.get(k).x - p[0], actors.get(k).z - p[1]) < 30) near = true;
            if (!near) break;
            p = world.freeSpot(rnd, 0, 0, world.size - 2);
        }
        a.x = p[0]; a.z = p[1]; a.yaw = (float) Math.atan2(a.x, a.z); a.safe = 3;
    }

    // ---------- ronde 4 vs 4 ----------
    private void startRound() {
        phase = BUY; phaseTime = BUY_TIME;
        clearWalls();
        pings.clear();
        for (Actor a : actors) a.order = 0;
        killcam = null; history.clear();
        effects.clear(); skillWait = 0;
        int[] side = {0, 0};
        for (Actor a : actors) {
            if (a.kind >= 2) { spawnZombie(a); continue; }
            if (!a.alive) { a.give(0, Data.PISTOL); a.give(1, -1); a.give(2, -1); a.cur = 0; a.armor = 0; }
            for (int s = 0; s < 3; s++) if (a.w[s] >= 0) a.ammo[s] = Data.MAG[a.w[s]];
            shape(a, round); arm(a);
            a.alive = !a.gone; a.gloo = 3; a.hp = a.maxHp; a.crouch = false; a.vy = 0; a.y = 0; a.target = null; a.goal = null; a.lastSeen = null;
            a.coins += Data.ROUND_COINS[Math.min(round, Data.ROUND_COINS.length) - 1];
            float sx = a.team == 0 ? -1 : 1;
            float[] p = mode == Data.ZOMBIE ? world.freeSpot(rnd, (side[0]++ - 1.5f) * 3f, -10, 2)
                    : world.freeSpot(rnd, sx * (world.size - 6), (side[a.team]++ - 2) * 3f, 2);
            a.x = p[0]; a.z = p[1]; a.yaw = sx > 0 ? (float) Math.PI / 2 : (float) -Math.PI / 2; a.pitch = 0;
            if (a.bot) botShop(a);
        }
        Msg m = new Msg(Msg.ROUND);
        int[] i = new int[1 + actors.size() * 5]; float[] f = new float[actors.size() * 3];
        i[0] = round;
        for (Actor a : actors) {
            int k = 1 + a.id * 5;
            i[k] = a.w[0]; i[k + 1] = a.w[1]; i[k + 2] = a.w[2]; i[k + 3] = a.cur; i[k + 4] = a.coins;
            f[a.id * 3] = a.x; f[a.id * 3 + 1] = a.z; f[a.id * 3 + 2] = a.yaw;
        }
        emit(m.i(i).f(f));
        reload = heal = cool = 0;
    }
    private void spawnZombie(Actor a) {
        a.shape(round);
        int index = a.id - (actors.size() - Data.ZOMBIES);
        a.alive = a.kind == 3 || index < Math.min(6 + round * 4, Data.ZOMBIES - 1);
        a.hp = a.maxHp; a.y = 0; a.vy = 0; a.stuck = 0; a.best = 1e9f; a.cool = 1; a.target = null;
        double turn = rnd.nextDouble() * Math.PI * 2;
        float[] p = world.freeSpot(rnd, (float) Math.cos(turn) * (world.size - 7), (float) Math.sin(turn) * (world.size - 7), 4);
        a.x = p[0]; a.z = p[1];
    }
    /** Zombie mengejar penyintas terdekat lalu mencakar. */
    private void zombie(Actor a, float dt) {
        Actor t = null; float best = 1e9f;
        for (Actor b : actors) {
            if (!b.alive || b.team == a.team) continue;
            float d = (float) Math.hypot(b.x - a.x, b.z - a.z);
            if (d < best) { best = d; t = b; }
        }
        if (t == null) return;
        float dx = (t.x - a.x) / (best + 1e-4f), dz = (t.z - a.z) / (best + 1e-4f);
        a.yaw = (float) Math.atan2(-dx, -dz);
        a.cool -= dt;
        if (best < .9f + a.scale * .6f) {
            a.stuck = 0;
            if (a.cool <= 0) { a.cool = 1.1f; damage(a, t, a.kind == 3 ? 18 + round * 2 : 6 + round, false); }
            return;
        }
        if (best < a.best - 1) { a.best = best; a.stuck = 0; }
        if ((a.stuck += dt) > 6) { // tersangkut: muncul lagi di dekat mangsa
            float[] p = world.freeSpot(rnd, t.x, t.z, 9);
            a.x = p[0]; a.z = p[1]; a.stuck = 0; a.best = 1e9f;
        }
        if (a.detour > 0) { a.detour -= dt; dx = (float) Math.cos(a.dir); dz = (float) Math.sin(a.dir); }
        float speed = (2.6f + round * .3f) * (a.kind == 3 ? .85f : 1) * dt;
        if (world.move(a, dx * speed, dz * speed, dt)) {
            if (a.ground && rnd.nextFloat() < .08f) a.vy = 7;
            if (a.detour <= 0) { a.detour = .8f; a.dir = (float) Math.atan2(dz, dx) + (rnd.nextBoolean() ? 1.6f : -1.6f); }
        }
    }
    private void botShop(Actor a) {
        if (a.armor < 50 && a.coins >= Data.PRICE[Data.ARMOR] && rnd.nextInt(7) <= tier + 2) buy(a, Data.ARMOR);
        // bot rank tinggi mengutamakan senjata bagus
        int[] wish = tier >= 3 ? new int[]{Data.AR, Data.SNIPER, Data.SHOTGUN, Data.SMG} : new int[]{Data.AR, Data.SMG, Data.SHOTGUN, Data.SNIPER};
        for (int c : wish) {
            if (a.w[1] >= 0 && a.w[2] >= 0) break;
            int gun = randomGun(c);
            if (a.coins >= Data.PRICE[gun]) buy(a, gun);
        }
    }
    /** Hanya host. */
    boolean buy(Actor a, int item) {
        if (mode != Data.TDM || phase != BUY || !a.alive || item <= Data.PISTOL || item >= Data.GUNS || a.coins < Data.PRICE[item]) return false;
        if (item == Data.ARMOR && a.armor >= 100) return false;
        if (!allowed(item) || (Data.isGun(item) && (a.w[1] == item || a.w[2] == item))) return false;
        a.coins -= Data.PRICE[item];
        give(a, item);
        return true;
    }
    private void give(Actor a, int kind) {
        int slot = -1;
        if (kind == Data.MED) a.meds++;
        else if (kind == Data.ARMOR) a.armor = 100;
        else {
            slot = a.w[1] < 0 ? 1 : a.w[2] < 0 ? 2 : a.cur == 0 ? 1 : a.cur;
            int old = a.w[slot];
            if (mode == Data.BR && old > 0) addLoot(old, a.x, a.z);
            a.give(slot, kind); a.cur = slot;
        }
        emit(new Msg(Msg.GOT).i(a.id, kind, slot));
    }
    private void endRound(int winner) {
        phase = ROUND_OVER; roundEndTimer = 3.5f;
        if (winner >= 0) {
            score[winner]++;
            for (Actor a : actors) if (a.team == winner) a.coins += Data.WIN_COINS;
        }
        emit(new Msg(Msg.ROUND_END).i(winner, score[0], score[1]));
    }
    private void checkRound() {
        int[] alive = {0, 0}; float[] hp = {0, 0};
        for (Actor a : actors) if (a.alive) { alive[a.team]++; hp[a.team] += a.hp; }
        if (mode == Data.ZOMBIE) {
            if (alive[0] == 0 || phaseTime <= 0) endRound(1);
            else if (alive[1] == 0) endRound(0);
            return;
        }
        if (alive[0] == 0 || alive[1] == 0) endRound(alive[0] > 0 ? 0 : alive[1] > 0 ? 1 : -1);
        else if (phaseTime <= 0) {
            if (alive[0] != alive[1]) endRound(alive[0] > alive[1] ? 0 : 1);
            else endRound(hp[0] == hp[1] ? -1 : hp[0] > hp[1] ? 0 : 1);
        }
    }

    // ---------- aturan ----------
    private void addLoot(int kind, float x, float z) {
        if (loot.size() >= 140) return;
        Loot l = new Loot(lootId++, kind, x, z);
        loot.add(l);
        emit(new Msg(Msg.LOOT_ADD).i(l.id, kind).f(x, z));
    }
    void takeLoot(Actor a, int id) {
        if (mode != Data.BR || !a.alive) return;
        for (Loot l : loot) {
            if (l.id != id) continue;
            if (Math.hypot(l.x - a.x, l.z - a.z) > 3.5) return;
            loot.remove(l);
            emit(new Msg(Msg.LOOT_DEL).i(id));
            give(a, l.kind);
            return;
        }
    }
    void damage(Actor from, Actor to, float dmg, boolean head) {
        if (phase != PLAY || !to.alive || from == to || from.team == to.team || to.safe > 0) return;
        if (to == self && on(Cheats.MISC, 0)) return;
        float d = dmg * (from == self && on(Cheats.MISC, 3) ? 5 : 1);
        if (from == self && on(Cheats.AIM, Cheats.ONE_HIT)) d = to.hp;
        else if (to.armor > 0) { float absorbed = Math.min(to.armor, d * .5f); to.armor -= absorbed; d -= absorbed; }
        float taken = Math.max(0, Math.min(to.hp, d));
        to.hp -= d;
        if (from == self && on(Cheats.MISC, Cheats.VAMPIRE)) self.hp = Math.min(self.maxHp, self.hp + taken * .5f);
        if (to.bot && to.target == null) { to.goal = to.lastSeen = new float[]{from.x, from.z}; to.memory = 3 + tier; to.think = Math.min(to.think, Math.max(.05f, .4f - tier * .07f)); }
        if (to.kind == 1 && to.skillCool <= 0 && to.hp < 250) castSkill(to, to.x, to.z);
        if (to.bot && to.kind == 0 && tier >= 3 && rnd.nextFloat() < .12f) { // bot pintar berlindung
            float dx = from.x - to.x, dz = from.z - to.z, n = (float) Math.hypot(dx, dz) + 1e-4f;
            if (n > 6) placeWall(to, to.x + dx / n * 1.8f, to.z + dz / n * 1.8f, Math.abs(dz) > Math.abs(dx), -1);
        }
        emit(new Msg(Msg.HURT).i(to.id, from.id, head ? 1 : 0).f(from.x, from.z, taken));
        if (to.hp <= 0) kill(to, from, head);
    }
    private void kill(Actor a, Actor by, boolean head) {
        a.hp = 0; a.alive = false; a.deaths++;
        if (by != null) { by.kills++; if (mode != Data.BR) by.coins += mode == Data.ZOMBIE ? Data.ZOMBIE_KILL_COINS : Data.KILL_COINS; }
        emit(new Msg(Msg.KILL).i(a.id, by == null ? -1 : by.id, head ? 1 : 0));
        if (mode == Data.BR) {
            int left = 0; for (Actor b : actors) if (b.alive) left++;
            a.place = left + 1;
            for (int s = 1; s < 3; s++) if (a.w[s] >= 0) addLoot(a.w[s], a.x + rnd.nextFloat() - .5f, a.z + rnd.nextFloat() - .5f);
            if (rnd.nextBoolean()) addLoot(Data.MED, a.x + 1, a.z);
        }
    }
    private void finish() {
        phase = DONE;
        int winner = -1;
        if (mode != Data.BR) {
            winner = mode == Data.ZOMBIE ? (score[1] > 0 ? 1 : 0) : score[0] > score[1] ? 0 : 1;
        } else {
            Actor best = null;
            for (Actor a : actors) if (a.alive && (best == null || a.hp > best.hp)) best = a;
            if (best != null) { best.place = 1; winner = best.team; }
        }
        int[] i = new int[3 + actors.size() * 3];
        i[0] = winner; i[1] = score[0]; i[2] = score[1];
        for (Actor a : actors) { i[3 + a.id * 3] = a.kills; i[4 + a.id * 3] = a.deaths; i[5 + a.id * 3] = a.place; }
        result = new Msg(Msg.END).i(i);
        emit(result);
    }

    // ---------- loop ----------
    public synchronized void update(float dt) {
        if (phase == DONE) return;
        if (room != null) network(dt);
        if (phase == DONE) return;
        if (host) simulate(dt); else time += dt;
        local(dt);
        tickWalls(dt);
        tickChat(dt);
        record(dt);
        skillWait = Math.max(0, skillWait - dt);
        for (Iterator<Effect> it = effects.iterator(); it.hasNext(); ) if ((it.next().life -= dt) <= 0) it.remove();
        for (Iterator<Tracer> it = tracers.iterator(); it.hasNext(); ) if ((it.next().life -= dt) <= 0) it.remove();
        toastTime -= dt; hurt = Math.max(0, hurt - dt); hitMark = Math.max(0, hitMark - dt);
        tickEmotes(dt);
        for (Iterator<Pop> it = pops.iterator(); it.hasNext(); ) if ((it.next().life -= dt) <= 0) it.remove(); kick = Math.max(0, kick - dt * 6);
        if (room != null && (netTimer -= dt) <= 0) {
            netTimer = .08f;
            if (host) room.send(snapshot());
            else room.send(new Msg(Msg.STATE).i(round, self.w[0], self.w[1], self.w[2], self.cur, self.crouch ? 1 : 0).f(self.x, self.y, self.z, self.yaw, self.pitch));
        }
    }

    private void simulate(float dt) {
        time += dt;
        admin();
        for (Actor a : actors) a.safe = Math.max(0, a.safe - dt);
        if (training) { admin(); for (Actor a : actors) a.skillCool -= dt; train(dt); return; }
        if (mode != Data.BR) {
            if (phase == BUY) {
                if ((phaseTime -= dt) <= 0) { phase = PLAY; phaseTime = mode == Data.DUEL ? 60 : mode == Data.ZOMBIE ? 180 : ROUND_TIME; }
                return;
            }
            if (phase == ROUND_OVER) {
                if ((roundEndTimer -= dt) <= 0) {
                    if (Math.max(score[0], score[1]) >= Data.winRounds(mode) || (mode == Data.ZOMBIE && score[1] > 0)) finish();
                    else { round++; startRound(); }
                }
                return;
            }
            phaseTime -= dt;
        } else {
            zoneR = Math.max(6, world.size * 1.45f - Math.max(0, time - 30) * (world.size * 1.4f / 240));
            for (Actor a : actors)
                if (a.alive && a.kind == 0 && Math.hypot(a.x, a.z) > zoneR && !(a == self && (on(Cheats.MISC, 0) || on(Cheats.MISC, Cheats.NO_ZONE)))) {
                    a.hp -= (3 + time / 40) * dt;
                    if (a.hp <= 0) kill(a, null, false);
                }
        }
        admin();
        if (mode == Data.BR) spawnDon();
        for (Actor a : actors) a.skillCool -= dt;
        for (Actor a : actors) if (a.alive && a.bot && !on(Cheats.MISC, 9)) { if (a.kind >= 2) zombie(a, dt); else think(a, dt); }
        if (mode != Data.BR) checkRound();
        else {
            int alive = 0, humans = 0;
            for (Actor a : actors) if (a.alive) { alive++; if (!a.bot) humans++; }
            if (alive <= 1 || humans == 0 || time >= BR_TIME) {
                if (humans > 0 || (endTimer += dt) > 4) finish(); // beri waktu untuk killcam
            }
        }
    }

    private void think(Actor a, float dt) {
        a.think -= dt; a.cool -= dt; a.memory -= dt;
        if (a.think <= 0) {
            a.think = Math.max(.1f, .28f - tier * .025f) + rnd.nextFloat() * .1f;
            Actor best = null; double bd = (mode == Data.BR ? 30 : 48) + tier * 5;
            for (Actor b : actors) {
                if (!b.alive || b.team == a.team) continue;
                double d = Math.hypot(b.x - a.x, b.z - a.z);
                if (d < bd && visible(a, b)) { best = b; bd = d; }
            }
            if (best != a.target) a.react = Math.max(.15f, .65f - tier * .08f) + rnd.nextFloat() * .25f;
            a.target = best;
            if (best != null) { a.lastSeen = new float[]{best.x, best.z}; a.memory = 2 + tier; }
            if (rnd.nextFloat() < .2f + tier * .04f) a.strafe *= -1;
            chooseGun(a, best == null ? 15 : (float) bd);
            boolean zoneDanger = mode == Data.BR && Math.hypot(a.x, a.z) > zoneR * .85f;
            boolean hurtBadly = a.hp < 25 + tier * 5;
            if (zoneDanger) a.goal = new float[]{0, 0};
            else if (best == null && a.order > 0) a.goal = a.orderAt; // turuti quick chat rekan
            else if (best == null) {
                Loot near = null; double ld = 18;
                for (Loot l : loot) {
                    if (l.kind == Data.MED ? a.meds >= 2 : l.kind == Data.ARMOR ? a.armor > 50 : a.w[1] >= 0 && a.w[2] >= 0) continue;
                    double d = Math.hypot(l.x - a.x, l.z - a.z);
                    if (d < ld) { near = l; ld = d; }
                }
                if (near != null) { a.goal = new float[]{near.x, near.z}; if (ld < 1.6) takeLoot(a, near.id); }
                else if (tier >= 1 && a.memory > 0 && a.lastSeen != null) a.goal = a.lastSeen; // kejar posisi terakhir
                else if (a.goal == null || Math.hypot(a.goal[0] - a.x, a.goal[1] - a.z) < 3 || rnd.nextFloat() < .03f) {
                    Actor prey = null;
                    if (mode != Data.BR && rnd.nextFloat() < .5f + tier * .06f)
                        for (Actor b : actors) if (b.alive && b.team != a.team && (prey == null || rnd.nextBoolean())) prey = b;
                    a.goal = prey != null ? new float[]{prey.x, prey.z}
                            : world.freeSpot(rnd, 0, 0, mode == Data.BR ? Math.min(zoneR * .7f, world.size) : world.size * .7f);
                }
                // isi peluru saat aman
                if (tier >= 2 && a.ammo[a.cur] < Data.MAG[a.gun()] / 2) { a.ammo[a.cur] = Data.MAG[a.gun()]; a.cool = Data.RELOAD[a.gun()]; }
            }
            if (hurtBadly && a.meds > 0 && (best == null || tier >= 4)) { a.meds--; a.hp = Math.min(a.maxHp, a.hp + 60); a.cool = Math.max(a.cool, 1); }
        }
        Actor t = a.target;
        int g = a.gun();
        float mx = 0, mz = 0, speed = 3.9f + tier * .3f;
        if (t != null && t.alive) {
            float dx = t.x - a.x, dz = t.z - a.z, d = (float) Math.hypot(dx, dz) + 1e-4f;
            a.yaw = (float) Math.atan2(-dx, -dz);
            a.pitch = (float) Math.atan2(t.y - a.y - .4f, d);
            float want = Data.CLS[g] == Data.SHOTGUN ? 6 : Data.CLS[g] == Data.SNIPER ? 35 : 14;
            float fwd = d > want ? 1 : d < want * .5f ? -1 : 0;
            if (tier >= 2 && a.hp < 35) fwd = -1; // mundur kalau sekarat
            float side = a.strafe * (.6f + tier * .07f);
            mx = dx / d * fwd - dz / d * side; mz = dz / d * fwd + dx / d * side;
            if (tier >= 4 && !a.crouch && a.ground && rnd.nextFloat() < dt * .5f) a.vy = 7; // lompat saat baku tembak
            if (tier >= 3 && rnd.nextFloat() < dt * (a.crouch ? 1.5f : .5f)) a.crouch = !a.crouch;
            if (a.crouch) speed *= .5f;
            a.react -= dt;
            if (a.react <= 0 && a.cool <= 0 && d < Data.RANGE[g] && (mode != Data.BR || time > 10)) botShoot(a, t, g);
        } else if (a.goal != null) {
            a.crouch = false;
            float dx = a.goal[0] - a.x, dz = a.goal[1] - a.z;
            if (Math.hypot(dx, dz) > .8) {
                if (a.detour > 0) { a.detour -= dt; dx = (float) Math.cos(a.dir); dz = (float) Math.sin(a.dir); }
                float n = (float) Math.hypot(dx, dz); mx = dx / n; mz = dz / n;
                a.yaw = (float) Math.atan2(-mx, -mz); a.pitch = 0;
            }
        }
        boolean hit = world.move(a, mx * speed * dt, mz * speed * dt, dt);
        if (hit && (mx != 0 || mz != 0)) {
            if (a.ground && rnd.nextFloat() < .08f) a.vy = 7;
            if (a.detour <= 0) { a.detour = .7f; a.dir = (float) Math.atan2(mz, mx) + (rnd.nextBoolean() ? 1.6f : -1.6f); a.strafe *= -1; }
        }
    }
    /** Bot rank tinggi memilih senjata sesuai jarak. */
    private void chooseGun(Actor a, float distance) {
        int best = 0; float bestScore = -1;
        for (int s = 0; s < 3; s++) {
            int w = a.w[s];
            if (w < 0) continue;
            int c = Data.CLS[w];
            float score = c == Data.PISTOL ? 1 : c == Data.AR ? 5 : c == Data.SMG ? 4 : 3;
            if (tier >= 2 && c == Data.SHOTGUN) score = distance < 10 ? 6 : 1.5f;
            if (tier >= 2 && c == Data.SNIPER) score = distance > 28 ? 6 : 1.5f;
            if (score > bestScore) { best = s; bestScore = score; }
        }
        if (best != a.cur) { a.cur = best; a.cool = Math.max(a.cool, .35f); }
    }
    private void botShoot(Actor a, Actor t, int g) {
        if (on(Cheats.MISC, Cheats.BOTS_DISARMED)) return;
        if (a.ammo[a.cur] <= 0) { a.ammo[a.cur] = Data.MAG[g]; a.cool = Data.RELOAD[g]; return; }
        a.ammo[a.cur]--;
        a.cool = Data.RATE[g] * (Data.CLS[g] == Data.SMG || Data.CLS[g] == Data.AR ? 1.6f : 1.3f) + (rnd.nextFloat() < .12f ? .7f : 0);
        float aim = (rnd.nextFloat() < tier * .06f ? 1.68f : 1.1f) * (t.crouch ? .68f : 1); // rank tinggi sering mengincar kepala
        float[] o = {a.x, a.y + World.eye(a) - .05f, a.z}, v = {t.x - o[0], t.y + aim - o[1], t.z - o[2]};
        float len = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) + 1e-4f;
        float err = Math.max(.006f, .068f - tier * .0105f) + Data.SPREAD[g];
        float[] f = new float[3 + Data.PELLETS[g] * 3];
        System.arraycopy(o, 0, f, 0, 3);
        for (int p = 0; p < Data.PELLETS[g]; p++) {
            float[] d = spread(v[0] / len, v[1] / len, v[2] / len, err);
            float dist = world.rayWall(o, d, Data.RANGE[g]);
            Actor target = null; int zone = Data.BODY;
            for (Actor b : actors) {
                if (!b.alive || b == a) continue;
                float[] h = World.rayActor(b, o, d);
                if (h[0] < dist) { dist = h[0]; target = b; zone = (int) h[1]; }
            }
            for (int k = 0; k < 3; k++) f[3 + p * 3 + k] = o[k] + d[k] * dist;
            if (target != null) damage(a, target, Data.hit(g, zone) * Math.min(1, .62f + tier * .07f), zone == Data.HEAD);
        }
        emit(new Msg(Msg.SHOT).i(a.id, g).f(f));
    }
    private float[] spread(float x, float y, float z, float s) {
        x += (rnd.nextFloat() - .5f) * 2 * s; y += (rnd.nextFloat() - .5f) * 2 * s; z += (rnd.nextFloat() - .5f) * 2 * s;
        float n = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / n, y / n, z / n};
    }

    // ---------- pemain lokal ----------
    private float[] forward() {
        float cp = (float) Math.cos(self.pitch);
        return new float[]{(float) -Math.sin(self.yaw) * cp, (float) Math.sin(self.pitch), (float) -Math.cos(self.yaw) * cp};
    }
    public synchronized void look(float dx, float dy, boolean invert) {
        float k = .006f * (ads ? adsSens * (Data.CLS[self.gun()] == Data.SNIPER ? .35f : .7f) : sens);
        if (lock != null) {
            if (Math.abs(dx) > 16) { lock = null; breakTime = .35f; } // geser cepat = lepas kunci
            else dx *= 1 - .45f * assist;
        }
        self.yaw -= dx * k;
        float pitch = self.pitch - dy * k * (invert ? -1 : 1);
        if (lock != null && pitch > self.pitch) pitch = Math.min(pitch, Math.max(self.pitch, aimAt(lock)[2])); // tarikan berhenti di kepala
        self.pitch = Math.max(-1.45f, Math.min(1.45f, pitch));
    }
    // ---------- killcam ----------
    /** Rekaman posisi 5 detik terakhir: tiap aktor {x, y, z, yaw, hidup}. */
    public static final class Killcam { public List<float[]> frames; public int killer, victim; public float time; }
    private final ArrayList<float[]> history = new ArrayList<>();
    public Killcam killcam;
    private float sample, endTimer;
    /** Dipanggil saat pemain lokal membunuh, untuk suara karakter. */
    public Runnable onKill;
    private void record(float dt) {
        if (killcam != null && (killcam.time += dt) * 15 >= killcam.frames.size() + 6) killcam = null;
        if ((sample -= dt) > 0 || !self.alive) return;
        sample = .1f;
        float[] f = new float[actors.size() * 5];
        for (Actor a : actors) {
            int k = a.id * 5;
            f[k] = a.x; f[k + 1] = a.y; f[k + 2] = a.z; f[k + 3] = a.yaw; f[k + 4] = a.alive ? 1 : 0;
        }
        history.add(f);
        if (history.size() > 50) history.remove(0);
    }
    private void startKillcam(int killer) {
        if (history.size() < 5) return;
        Killcam k = new Killcam();
        k.frames = new ArrayList<>(history); k.killer = killer; k.victim = self.id;
        killcam = k;
        history.clear();
    }

    // ---------- ping & quick chat ----------
    public static final String[] CHATS = {"Musuh di sini!", "Butuh bantuan!", "Ayo maju!", "Bertahan di sini",
            "Aku butuh medkit", "Awas sniper!", "Mundur dulu!", "Serang bareng!",
            "Aku lindungi kamu", "Ikuti aku", "Mantap!", "Makasih", "Maaf", "GG!"};
    public static final class Ping { public int actor, type; public float x, y, z, life = 6; }
    public static final class Chat { public String text; public float life = 5; }
    public final List<Ping> pings = new ArrayList<>();
    public final Deque<Chat> chats = new ArrayDeque<>();
    /** Titik yang dibidik; "bantuan" dan "bertahan" memakai posisi sendiri. */
    public synchronized void quickChat(int type) {
        if (!self.alive || self.chatWait > 0 || type < 0 || type >= CHATS.length) return;
        float x = self.x, y = self.y, z = self.z;
        if (type == 0 || type == 2) {
            float eye = self.y + World.eye(self), cp = (float) Math.cos(self.pitch);
            float[] o = {self.x, eye, self.z}, d = {(float) -Math.sin(self.yaw) * cp, (float) Math.sin(self.pitch), (float) -Math.cos(self.yaw) * cp};
            float t = world.rayWall(o, d, 60);
            if (d[1] < -.01f) t = Math.min(t, eye / -d[1]);
            x = o[0] + d[0] * t; y = Math.max(0, o[1] + d[1] * t); z = o[2] + d[2] * t;
        }
        self.chatWait = 2;
        if (host) sendChat(self, type, x, y, z);
        else room.send(new Msg(Msg.CHAT).i(type).f(x, y, z));
    }
    /** Hanya host: bot satu tim ikut menuruti perintah. */
    private void sendChat(Actor a, int type, float x, float y, float z) {
        if (!a.alive || type < 0 || type >= CHATS.length || Float.isNaN(x + y + z) || Math.abs(x) > world.size || Math.abs(z) > world.size) return;
        for (Actor b : actors) if (b != a && b.bot && b.alive && b.team == a.team && b.kind == 0) { b.orderAt = new float[]{x, z}; b.order = 8; }
        Msg m = new Msg(Msg.CHAT_FX).i(a.id, type).f(x, y, z);
        addChat(m);
        if (room != null) room.send(m);
    }
    private void addChat(Msg m) {
        if (m.i.length < 2 || m.f.length < 3 || m.i[0] < 0 || m.i[0] >= actors.size() || m.i[1] < 0 || m.i[1] >= CHATS.length) return;
        Actor a = actors.get(m.i[0]);
        if (a.team != self.team) return; // hanya untuk tim sendiri
        for (Iterator<Ping> it = pings.iterator(); it.hasNext(); ) if (it.next().actor == a.id) it.remove();
        Ping p = new Ping();
        p.actor = a.id; p.type = m.i[1]; p.x = m.f[0]; p.y = m.f[1]; p.z = m.f[2];
        pings.add(p);
        Chat c = new Chat();
        c.text = a.name + ": " + CHATS[p.type];
        chats.addLast(c);
        if (chats.size() > 4) chats.removeFirst();
        if (a != self) fx.sound(3, .8f);
    }
    private void tickChat(float dt) {
        for (Iterator<Ping> it = pings.iterator(); it.hasNext(); ) if ((it.next().life -= dt) <= 0) it.remove();
        for (Iterator<Chat> it = chats.iterator(); it.hasNext(); ) if ((it.next().life -= dt) <= 0) it.remove();
        for (Actor a : actors) { a.chatWait = Math.max(0, a.chatWait - dt); a.order = Math.max(0, a.order - dt); }
    }

    // ---------- spray ----------
    public static final class Spray { public int actor; public float x, y, z, nx, nz; }
    public final List<Spray> sprays = new ArrayList<>();
    private void addSpray(Msg m) {
        if (m.i.length < 1 || m.f.length < 5 || m.i[0] < 0 || m.i[0] >= actors.size()) return;
        for (Iterator<Spray> it = sprays.iterator(); it.hasNext(); ) if (it.next().actor == m.i[0]) it.remove(); // satu per pemain
        Spray s = new Spray();
        s.actor = m.i[0]; s.x = m.f[0]; s.y = m.f[1]; s.z = m.f[2]; s.nx = m.f[3]; s.nz = m.f[4];
        sprays.add(s);
    }
    public synchronized void spray() {
        if (!self.alive) return;
        float[] o = {self.x, self.y + World.eye(self), self.z}, d = forward();
        float far = world.rayWall(o, d, 7);
        float x = o[0] + d[0] * far, y = o[1] + d[1] * far, z = o[2] + d[2] * far;
        float[] n = far < 6.9f ? world.wallNormal(x, y, z) : null;
        if (n == null) { say("Dekati tembok untuk menyemprot"); return; }
        Msg m = new Msg(host ? Msg.SPRAY_FX : Msg.SPRAY).i(self.id).f(x + n[0] * .03f, y, z + n[1] * .03f, n[0], n[1]);
        if (host) emit(m);
        else { addSpray(m); room.send(m); }
    }

    // ---------- skill ----------
    public static final class Effect { public int actor, type; public float x, z, life; }
    public final List<Effect> effects = new ArrayList<>();
    private float dash;
    private boolean visible(Actor a, Actor b) {
        for (Effect e : effects) {
            if (e.type != 1) continue;
            float dx = b.x - a.x, dz = b.z - a.z, len = dx * dx + dz * dz + 1e-4f;
            float t = Math.max(0, Math.min(1, ((e.x - a.x) * dx + (e.z - a.z) * dz) / len));
            if (Math.hypot(a.x + dx * t - e.x, a.z + dz * t - e.z) < 3) return false;
        }
        return world.sees(a, b);
    }
    private void addEffect(Msg m) {
        if (effects.size() >= 30) return;
        Effect e = new Effect();
        e.actor = m.i[0]; e.type = m.i[1]; e.x = m.f[0]; e.z = m.f[1]; e.life = e.type == 1 ? 8 : 3;
        effects.add(e);
    }
    /** Hanya host: perisai dan asap. Jenis skill ditentukan baju, bukan pesan. */
    private void castSkill(Actor a, float x, float z) {
        int type = Data.skill(a.skinChar);
        if (!a.alive || phase != PLAY || type == 0 || a.skillCool > 1 || Float.isNaN(x + z)) return;
        a.skillCool = Data.SKILL_COOL;
        if (type == 2) a.safe = 3;
        Msg m = new Msg(Msg.SKILL_FX).i(a.id, type).f(x, z);
        addEffect(m);
        if (room != null) room.send(m);
    }
    public float skillWait;
    public synchronized void useSkill() {
        if (!self.alive || phase != PLAY || skillWait > 0) return;
        skillWait = Data.SKILL_COOL;
        if (Data.skill(self.skinChar) == 0) { dash = .25f; fx.sound(1, .5f); return; }
        float x = self.x - (float) Math.sin(self.yaw) * 4, z = self.z - (float) Math.cos(self.yaw) * 4;
        if (host) castSkill(self, x, z); else room.send(new Msg(Msg.SKILL).f(x, z));
    }

    // ---------- dinding gloo ----------
    public static final class Wall { public World.Box box; public int skin; float life = 15; }
    public final List<Wall> walls = new ArrayList<>();
    private void clearWalls() { for (Wall w : walls) world.remove(w.box); walls.clear(); }
    private void tickWalls(float dt) {
        for (Iterator<Wall> it = walls.iterator(); it.hasNext(); ) {
            Wall w = it.next();
            if ((w.life -= dt) <= 0) { world.remove(w.box); it.remove(); }
        }
    }
    private void addWall(Msg m) {
        if (walls.size() >= 40) return;
        Wall w = new Wall();
        w.box = world.wall(m.f[0], m.f[1], m.i[0] == 1); w.skin = m.i[1];
        walls.add(w);
    }
    /** Hanya host. Ditolak kalau menimpa pemain. */
    private boolean placeWall(Actor a, float x, float z, boolean alongX, int skin) {
        if (!a.alive || a.gloo <= 0 || phase != PLAY || Float.isNaN(x + z)) return false;
        float hx = (alongX ? 1.5f : .25f) + .43f, hz = (alongX ? .25f : 1.5f) + .43f;
        for (Actor b : actors) if (b.alive && Math.abs(b.x - x) < hx && Math.abs(b.z - z) < hz) return false;
        a.gloo--;
        Msg m = new Msg(Msg.WALL_ADD).i(alongX ? 1 : 0, skin).f(x, z);
        addWall(m);
        if (room != null) room.send(m);
        return true;
    }
    public int wallSkin = -1;
    public synchronized void gloo() {
        if (!self.alive || phase != PLAY || self.gloo <= 0) return;
        float fx0 = (float) -Math.sin(self.yaw), fz0 = (float) -Math.cos(self.yaw);
        float x = self.x + fx0 * 1.8f, z = self.z + fz0 * 1.8f;
        boolean alongX = Math.abs(fz0) > Math.abs(fx0);
        if (host) { if (!placeWall(self, x, z, alongX, wallSkin)) say("Tidak bisa dipasang di situ"); }
        else { self.gloo--; room.send(new Msg(Msg.WALL).i(alongX ? 1 : 0, wallSkin).f(x, z)); }
    }

    // ---------- menu admin ----------
    /** Diisi hanya kalau boleh: lawan bot atau pembuat custom room. */
    public Cheats cheats = new Cheats();
    /** Custom room tanpa bot: pemain yang keluar tidak diganti bot. */
    private boolean noBots;
    private boolean on(int tab, int i) { return cheats.get(tab, i); }
    private boolean enemy(Actor a) { return a.alive && a != self && a.team != self.team; }
    private Actor aimbot() {
        if (!on(Cheats.AIM, 0) && !on(Cheats.AIM, 1)) return null;
        Actor best = null; float bd = 1e9f;
        for (Actor a : actors) {
            if (!enemy(a)) continue;
            float[] t = aimAt(a);
            float angle = (float) Math.hypot(t[0], t[1] - self.pitch);
            if (!on(Cheats.AIM, 3) && angle > .6f) continue;
            if (!on(Cheats.AIM, 2) && !on(Cheats.AIM, 9) && !world.sees(self, a)) continue;
            float score = on(Cheats.AIM, Cheats.WEAKEST) ? a.hp + a.armor : angle;
            if (score < bd) { bd = score; best = a; }
        }
        if (best != null) {
            float[] t = aimAt(best);
            self.yaw += t[0];
            self.pitch = on(Cheats.AIM, 0) ? t[2] : t[1];
        }
        return best;
    }
    private void admin() {
        if (on(Cheats.MISC, 6)) self.hp = self.maxHp;
        if (on(Cheats.MISC, 7)) self.armor = 100;
        if (on(Cheats.MISC, 8) && mode != Data.BR) self.coins = 99999;
        if (on(Cheats.MISC, Cheats.MEDS)) self.meds = Math.max(self.meds, 3);
        if (on(Cheats.MISC, Cheats.NO_COOL)) self.skillCool = 0;
    }

    // ---------- aim lengket ----------
    /** Kekuatan bantuan bidik 0..1; 0 = mati. */
    public float assist = .7f;
    /** Jari sedang menekan tombol tembak. */
    public boolean aiming;
    private Actor lock;
    private float breakTime, holdTime;

    public synchronized Actor locked() { return lock; }
    private float sticky() { return on(Cheats.AIM, Cheats.STICKY) ? 1.6f : assist; }
    private static float wrap(float a) { return (float) Math.atan2(Math.sin(a), Math.cos(a)); }
    /** {selisih yaw, pitch dada, pitch kepala, jarak} dari mata pemain ke target. */
    private float[] aimAt(Actor a) {
        float dx = a.x - self.x, dz = a.z - self.z, d = (float) Math.hypot(dx, dz) + 1e-3f;
        float eye = self.y + World.eye(self);
        return new float[]{wrap((float) Math.atan2(-dx, -dz) - self.yaw),
                (float) Math.atan2(a.y + (a.crouch ? .65f : 1.1f) - eye, d), (float) Math.atan2(a.y + (a.crouch ? 1.12f : 1.7f) - eye, d), d};
    }
    /** Seberapa jauh target dari titik bidik; negatif kalau tidak bisa dikunci. */
    private float error(Actor a, float slack) {
        if (!a.alive || a == self || a.team == self.team) return -1;
        float[] t = aimAt(a);
        if (t[3] > Data.RANGE[self.gun()]) return -1;
        float side = Math.abs(t[0]), up = self.pitch < t[1] ? t[1] - self.pitch : self.pitch > t[2] ? self.pitch - t[2] : 0;
        float cone = (.09f + .9f / Math.max(4, t[3])) * (.5f + sticky()) * slack;
        if (side > cone || up > cone * 1.6f || !visible(self, a)) return -1;
        return (float) Math.hypot(side, up);
    }
    /** Menempel ke dada musuh; geser ke atas untuk menarik bidikan ke kepala (berhenti di kepala). */
    private void aimAssist(float dt) {
        breakTime -= dt;
        holdTime = fire || aiming || ads ? .25f : holdTime - dt;
        if (sticky() <= 0 || holdTime <= 0 || breakTime > 0 || !self.alive || phase != PLAY) { lock = null; return; }
        if (lock != null && error(lock, 1.7f) < 0) lock = null;
        if (lock == null) {
            float best = 1e9f;
            for (Actor a : actors) { float e = error(a, 1); if (e >= 0 && e < best) { best = e; lock = a; } }
        }
        if (lock == null) return;
        float[] t = aimAt(lock);
        float pull = Math.min(1, dt * 14 * sticky());
        self.yaw += t[0] * pull;
        if (self.pitch < t[1]) self.pitch += (t[1] - self.pitch) * pull;
        else if (self.pitch > t[2]) self.pitch += (t[2] - self.pitch) * Math.min(1, dt * 30 * sticky());
    }
    public synchronized void toggleCrouch() { if (self.alive) self.crouch = !self.crouch; }
    public synchronized void startReload() {
        int g = self.gun();
        if (reload <= 0 && self.ammo[self.cur] < Data.MAG[g]) { reload = on(Cheats.AIM, Cheats.FAST_RELOAD) ? .02f : Data.RELOAD[g]; fx.sound(3, .6f); }
    }
    public synchronized void swap(int slot) {
        if (self.w[slot] >= 0 && slot != self.cur) { self.cur = slot; reload = 0; cool = .3f; ads = false; }
    }
    public synchronized Loot nearLoot() {
        Loot best = null; double bd = 2.5;
        for (Loot l : loot) { double d = Math.hypot(l.x - self.x, l.z - self.z); if (d < bd) { best = l; bd = d; } }
        return best;
    }
    public synchronized void pickup() {
        Loot l = nearLoot();
        if (l == null || !self.alive) return;
        if (host) takeLoot(self, l.id); else room.send(new Msg(Msg.PICK).i(l.id));
    }
    public synchronized void useMed() {
        if (self.meds > 0 && heal <= 0 && self.alive && self.hp < self.maxHp) heal = 2.5f;
    }
    public synchronized void requestBuy(int item) {
        if (phase != BUY) return;
        if (!allowed(item)) { say("Room ini khusus sniper"); return; }
        if (host) { if (!buy(self, item)) say("Koin kurang / sudah punya"); }
        else if (self.coins >= Data.PRICE[item]) room.send(new Msg(Msg.BUY).i(item));
        else say("Koin kurang");
    }
    private boolean aimingAtEnemy() {
        float[] o = {self.x, self.y + World.eye(self), self.z}, d = forward();
        float wall = on(Cheats.AIM, 7) ? 600 : Data.RANGE[self.gun()];
        if (!on(Cheats.AIM, 9)) wall = world.rayWall(o, d, wall);
        for (Actor a : actors) if (a.alive && a.team != self.team && World.rayActor(a, o, d)[0] < wall) return true;
        return false;
    }
    void shoot() {
        int g = self.gun();
        if (self.ammo[self.cur] <= 0) { startReload(); return; }
        if (!on(Cheats.MISC, 1)) self.ammo[self.cur]--;
        cool = Data.RATE[g] * (on(Cheats.MISC, 2) ? .35f : 1); heal = 0; kick = on(Cheats.AIM, 5) ? 0 : 1; fx.sound(Data.CLS[g] <= Data.SMG ? 0 : 1, 1);
        float[] o = {self.x, self.y + World.eye(self), self.z}, fw = forward();
        float s = Data.SPREAD[g] * (ads ? .35f : Data.CLS[g] == Data.SNIPER && !on(Cheats.AIM, Cheats.NOSCOPE) ? 25 : 1) * (self.crouch ? .65f : 1) * (lock != null ? .6f : 1) * (on(Cheats.AIM, 6) ? 0 : 1);
        float range = on(Cheats.AIM, 7) ? 600 : Data.RANGE[g];
        float[] f = new float[3 + Data.PELLETS[g] * 3];
        System.arraycopy(o, 0, f, 0, 3);
        Map<Integer, Integer> hits = new HashMap<>();
        Actor silent = silentTarget();
        for (int p = 0; p < Data.PELLETS[g]; p++) {
            if (silent != null) { // peluru langsung ke bagian tubuh pilihan
                float[] at = zonePoint(silent, cheats.zone);
                System.arraycopy(at, 0, f, 3 + p * 3, 3);
                hits.merge(silent.id * 4 + (on(Cheats.AIM, 4) ? Data.HEAD : cheats.zone), 1, Integer::sum);
                continue;
            }
            float[] d = spread(fw[0], fw[1], fw[2], s);
            float dist = on(Cheats.AIM, 9) ? range : world.rayWall(o, d, range);
            Actor target = null; int zone = Data.BODY;
            for (Actor a : actors) {
                if (!a.alive || a == self || (on(Cheats.AIM, 9) && a.team == self.team)) continue;
                float[] h = World.rayActor(a, o, d);
                if (h[0] < dist) { dist = h[0]; target = a; zone = (int) h[1]; }
            }
            for (int k = 0; k < 3; k++) f[3 + p * 3 + k] = o[k] + d[k] * dist;
            if (target != null && target.team != self.team) hits.merge(target.id * 4 + (on(Cheats.AIM, 4) ? Data.HEAD : zone), 1, Integer::sum);
        }
        Msg shot = new Msg(Msg.SHOT).i(self.id, g).f(f);
        addTracers(shot);
        if (room != null) room.send(shot);
        for (Map.Entry<Integer, Integer> h : hits.entrySet()) {
            int id = h.getKey() / 4, zone = h.getKey() % 4;
            if (host) for (int n = 0; n < h.getValue(); n++) damage(self, actors.get(id), Data.hit(g, zone), zone == Data.HEAD);
            else room.send(new Msg(Msg.HIT).i(id, g, zone, h.getValue()));
            if (host && on(Cheats.AIM, Cheats.BOOM)) explode(actors.get(id), g);
        }
        if (!on(Cheats.AIM, 5)) self.pitch = Math.min(1.45f, self.pitch + (Data.CLS[g] == Data.SNIPER ? .03f : .006f));
        if (self.ammo[self.cur] == 0) startReload();
    }
    /** Titik tengah bagian tubuh, untuk AIM Silent. */
    public static float[] zonePoint(Actor a, int zone) {
        float neck = (a.crouch ? .9f : 1.45f) * a.scale;
        float y = zone == Data.HEAD ? neck + .22f * a.scale : neck * (zone == Data.LEGS ? .28f : zone == Data.BODY ? .63f : .88f);
        return new float[]{a.x, a.y + y, a.z};
    }
    /** Musuh yang akan kena AIM Silent walaupun peluru ditembakkan ke arah lain; null kalau tidak ada. */
    public Actor silentTarget() {
        if (!on(Cheats.AIM, Cheats.SILENT) || !self.alive) return null;
        Actor best = null; float bd = 1e9f;
        float range = on(Cheats.AIM, 7) ? 600 : Data.RANGE[self.gun()];
        for (Actor a : actors) {
            if (!enemy(a) || a.safe > 0) continue;
            float[] t = aimAt(a);
            if (t[3] > range || (on(Cheats.AIM, Cheats.SILENT_FOV) && Math.abs(t[0]) > .7f)) continue;
            if (!on(Cheats.AIM, Cheats.SILENT_WALL) && !on(Cheats.AIM, 9) && !visible(self, a)) continue;
            float score = on(Cheats.AIM, Cheats.WEAKEST) ? a.hp + a.armor : t[3];
            if (score < bd) { bd = score; best = a; }
        }
        return best;
    }
    private void explode(Actor at, int g) {
        for (Actor a : actors) if (a != at && enemy(a) && Math.hypot(a.x - at.x, a.z - at.z) < 4) damage(self, a, Data.hit(g, Data.BODY), false);
    }
    private void teleport() {
        Actor best = null; double bd = 1e9;
        for (Actor a : actors) if (enemy(a) && Math.hypot(a.x - self.x, a.z - self.z) < bd) { best = a; bd = Math.hypot(a.x - self.x, a.z - self.z); }
        if (best == null) return;
        float[] p = world.freeSpot(rnd, best.x, best.z, 5);
        self.x = p[0]; self.z = p[1]; self.y = best.y; self.vy = 0;
        self.yaw = (float) Math.atan2(-(best.x - self.x), -(best.z - self.z));
    }
    private void local(float dt) {
        cool -= dt;
        if (!self.alive || phase == DONE) return;
        float mx = moveX, my = moveY, len = (float) Math.hypot(mx, my);
        if (len > 1) { mx /= len; my /= len; }
        float speed = (ads || heal > 0 || self.crouch ? 3 : 6) * (on(Cheats.MISC, 4) ? 2.2f : 1) * dt;
        if ((dash -= dt) > 0) { speed = 26 * dt; if (len < .1f) { mx = 0; my = 1; } }
        if (phase == BUY) speed = 0;
        float sin = (float) Math.sin(self.yaw), cos = (float) Math.cos(self.yaw);
        self.noclip = on(Cheats.MISC, Cheats.NOCLIP);
        if (on(Cheats.MISC, Cheats.TELEPORT) && phase == PLAY) { cheats.toggle(Cheats.MISC, Cheats.TELEPORT); teleport(); }
        if (jump && (self.ground || on(Cheats.MISC, Cheats.FLY)) && phase != BUY) { if (self.crouch) self.crouch = false; else self.vy = on(Cheats.MISC, 5) ? 13 : 7.2f; }
        jump = false;
        world.move(self, (mx * cos - my * sin) * speed, (-mx * sin - my * cos) * speed, dt);
        if (reload > 0 && (reload -= dt) <= 0) self.ammo[self.cur] = Data.MAG[self.gun()];
        if (heal > 0 && (heal -= dt) <= 0) {
            if (host) healActor(self); else room.send(new Msg(Msg.HEAL));
            fx.sound(2, .7f);
        }
        if (phase != PLAY) return;
        Actor bot = aimbot();
        if (bot == null) aimAssist(dt); else lock = bot;
        boolean auto = self.emote < 0 && ((autofire && aimingAtEnemy()) || (on(Cheats.AIM, 8) && (bot != null || aimingAtEnemy())));
        if ((fire || auto) && cool <= 0 && reload <= 0) {
            shoot();
            int g = self.gun();
            int c = Data.CLS[g];
            if ((c == Data.SNIPER || c == Data.SHOTGUN || c == Data.PISTOL) && !auto && !on(Cheats.MISC, 2)) fire = false;
        }
    }
    private void healActor(Actor a) { if (a.meds > 0 && a.alive) { a.meds--; a.hp = Math.min(a.maxHp, a.hp + 60); } }

    // ---------- jaringan ----------
    private void emit(Msg m) {
        if (room != null) room.send(m);
        present(m);
    }
    private void network(float dt) {
        silence += dt;
        for (Msg m; (m = room.inbox.poll()) != null; ) {
            try {
                if (host) fromClient(m); else fromHost(m);
            } catch (RuntimeException ignored) { } // pesan rusak dari luar diabaikan
            if (phase == DONE) return;
        }
        if (!host && (silence > 8 || room.lost())) { hostLost = true; phase = DONE; }
        if (host) for (Iterator<Map.Entry<String, Actor>> it = remote.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Actor> e = it.next();
            float q = quiet.getOrDefault(e.getKey(), 0f) + dt;
            quiet.put(e.getKey(), q);
            if (q > 8) { drop(e.getValue()); it.remove(); }
        }
    }
    private void fromClient(Msg m) {
        Actor a = remote.get(m.from);
        if (a == null) { if (m.type == Msg.HELLO) room.send(to(new Msg(Msg.BUSY), m.from)); return; }
        quiet.put(m.from, 0f);
        if (m.type == Msg.STATE && m.i[0] == round && a.alive) {
            for (float v : m.f) if (Float.isNaN(v) || Math.abs(v) > 1000) return;
            a.x = m.f[0]; a.y = m.f[1]; a.z = m.f[2]; a.yaw = m.f[3]; a.pitch = m.f[4];
            a.crouch = m.i.length > 5 && m.i[5] == 1;
            if (m.i[4] >= 0 && m.i[4] < 3 && a.w[m.i[4]] >= 0) a.cur = m.i[4];
        } else if (m.type == Msg.SHOT && a.alive && Data.isGun(m.i[1]) && m.f.length >= 6 && m.f.length <= 27) {
            m.i[0] = a.id;
            m.to = "";
            room.send(m); // diteruskan ke pemain lain
            addTracers(m);
        } else if (m.type == Msg.HIT && a.alive) {
            int g = m.i[1];
            if (!Data.isGun(g) || g != a.gun() || m.i[0] < 0 || m.i[0] >= actors.size()) return;
            for (int n = 0; n < Math.min(m.i[3], Data.PELLETS[g]); n++) damage(a, actors.get(m.i[0]), Data.hit(g, m.i[2]), m.i[2] == Data.HEAD);
        } else if (m.type == Msg.PICK) takeLoot(a, m.i[0]);
        else if (m.type == Msg.HEAL) healActor(a);
        else if (m.type == Msg.EMOTE && a.alive && m.i.length >= 1) {
            setEmote(a, m.i[0]);
            room.send(new Msg(Msg.EMOTE_FX).i(a.id, a.emote));
        } else if (m.type == Msg.SPRAY && m.f.length >= 5) { m.i = new int[]{a.id}; m.type = Msg.SPRAY_FX; m.to = ""; emit(m); }
        else if (m.type == Msg.CHAT && m.f.length >= 3 && m.i.length >= 1 && a.chatWait <= 0) { a.chatWait = 1.5f; sendChat(a, m.i[0], m.f[0], m.f[1], m.f[2]); }
        else if (m.type == Msg.SKILL && m.f.length >= 2 && Math.hypot(m.f[0] - a.x, m.f[1] - a.z) < 8) castSkill(a, m.f[0], m.f[1]);
        else if (m.type == Msg.WALL && m.f.length >= 2 && Math.hypot(m.f[0] - a.x, m.f[1] - a.z) < 5) placeWall(a, m.f[0], m.f[1], m.i[0] == 1, m.i[1]);
        else if (m.type == Msg.BUY) buy(a, m.i[0]);
        else if (m.type == Msg.LEAVE) { drop(a); remote.remove(m.from); }
    }
    private void drop(Actor a) {
        if (noBots) { a.gone = true; a.alive = false; }
        else { a.bot = true; a.name += " [BOT]"; }
    }
    private static Msg to(Msg m, String id) { m.to = id; return m; }
    private Msg snapshot() {
        int n = actors.size();
        int[] i = new int[6 + n * 5]; float[] f = new float[3 + n * 7];
        i[0] = round; i[1] = phase; i[2] = score[0]; i[3] = score[1]; i[4] = n;
        f[0] = time; f[1] = phaseTime; f[2] = zoneR;
        for (Actor a : actors) {
            int k = 6 + a.id * 5, j = 3 + a.id * 7;
            i[k] = (a.alive ? 1 : 0) | (a.crouch ? 2 : 0); i[k + 1] = a.gun(); i[k + 2] = a.kills; i[k + 3] = a.coins; i[k + 4] = a.meds;
            f[j] = a.x; f[j + 1] = a.y; f[j + 2] = a.z; f[j + 3] = a.yaw; f[j + 4] = a.pitch; f[j + 5] = a.hp; f[j + 6] = a.armor;
        }
        return new Msg(Msg.SNAP).i(i).f(f);
    }
    private void fromHost(Msg m) {
        silence = 0;
        switch (m.type) {
            case Msg.SNAP:
                round = m.i[0]; phase = m.i[1]; score[0] = m.i[2]; score[1] = m.i[3];
                time = m.f[0]; phaseTime = m.f[1]; zoneR = m.f[2];
                for (Actor a : actors) {
                    int k = 6 + a.id * 5, j = 3 + a.id * 7;
                    boolean now = (m.i[k] & 1) == 1;
                    if (a.kind == 1 && now && !a.alive) say("BOS DON MUNCUL!");
                    a.alive = now; if (a != self) a.crouch = (m.i[k] & 2) != 0; a.kills = m.i[k + 2]; a.coins = m.i[k + 3]; a.meds = m.i[k + 4];
                    a.hp = m.f[j + 5]; a.armor = m.f[j + 6];
                    if (a != self) { a.x = m.f[j]; a.y = m.f[j + 1]; a.z = m.f[j + 2]; a.yaw = m.f[j + 3]; a.pitch = m.f[j + 4]; a.w[0] = m.i[k + 1]; a.cur = 0; }
                }
                return;
            case Msg.SHOT: if (m.i[0] != self.id) present(m); return;
            case Msg.ROUND:
                round = m.i[0]; phase = BUY; phaseTime = BUY_TIME;
                clearWalls(); killcam = null; history.clear(); effects.clear(); skillWait = 0;
                for (Actor a : actors) {
                    int k = 1 + a.id * 5;
                    a.gloo = 3;
                    a.give(0, m.i[k]); a.give(1, m.i[k + 1]); a.give(2, m.i[k + 2]); a.cur = m.i[k + 3]; a.coins = m.i[k + 4];
                    a.x = m.f[a.id * 3]; a.z = m.f[a.id * 3 + 1]; a.yaw = m.f[a.id * 3 + 2]; a.y = 0; a.vy = 0; a.pitch = 0; a.crouch = false; shape(a, round); arm(a); a.alive = a.kind < 2; a.hp = a.maxHp;
                }
                reload = heal = cool = 0;
                break;
            case Msg.GOT: if (m.i[0] == self.id && m.i[2] >= 0) { self.give(m.i[2], m.i[1]); self.cur = m.i[2]; reload = 0; } break;
            case Msg.KILL: actors.get(m.i[0]).alive = false; break;
            case Msg.LOOT_ADD: loot.add(new Loot(m.i[0], m.i[1], m.f[0], m.f[1])); break;
            case Msg.LOOT_DEL: for (Iterator<Loot> it = loot.iterator(); it.hasNext(); ) if (it.next().id == m.i[0]) it.remove(); break;
            case Msg.WALL_ADD: addWall(m); break;
            case Msg.SPRAY_FX: addSpray(m); return;
            case Msg.EMOTE_FX: if (m.i[0] != self.id) setEmote(actors.get(m.i[0]), m.i[1]); return;
            case Msg.CHAT_FX: addChat(m); return;
            case Msg.SKILL_FX: addEffect(m); break;
            case Msg.END: result = m; phase = DONE; break;
            default: break;
        }
        present(m);
    }

    // ---------- efek ----------
    private Actor watching;
    private boolean canWatch(Actor a) { return a != self && a.alive && (mode == Data.BR || a.team == self.team); }
    /** Aktor yang sudut pandangnya dipakai kamera. */
    public synchronized Actor viewer() {
        if (self.alive) return self;
        if (watching == null || !canWatch(watching)) nextViewer();
        return watching == null ? self : watching;
    }
    public synchronized void nextViewer() {
        int from = watching == null ? 0 : watching.id + 1;
        watching = null;
        for (int k = 0; k < actors.size(); k++) {
            Actor a = actors.get((from + k) % actors.size());
            if (canWatch(a)) { watching = a; return; }
        }
    }
    private void say(String t) { toast = t; toastTime = 2; }
    private void addTracers(Msg m) {
        for (int k = 3; k + 2 < m.f.length; k += 3) {
            Tracer t = new Tracer();
            t.a = new float[]{m.f[0], m.f[1] - .18f, m.f[2]};
            t.b = new float[]{m.f[k], m.f[k + 1], m.f[k + 2]};
            tracers.add(t);
        }
    }
    private void present(Msg m) {
        if (self == null) return;
        switch (m.type) {
            case Msg.SPRAY_FX: if (host) addSpray(m); break;
            case Msg.SHOT: {
                addTracers(m);
                float d = (float) Math.hypot(m.f[0] - self.x, m.f[2] - self.z);
                if (d < 70) fx.sound(Data.isGun(m.i[1]) && Data.CLS[m.i[1]] <= Data.SMG ? 0 : 1, .6f * (1 - d / 70));
                break;
            }
            case Msg.HURT:
                if (m.i[0] == self.id) { hurt = .5f; heal = 0; hurtAngle = (float) Math.atan2(-(m.f[0] - self.x), -(m.f[1] - self.z)) - self.yaw; fx.sound(4, .8f); }
                if (m.i[1] == self.id) {
                    hitMark = .15f; headHit = m.i[2] == 1; fx.sound(2, .5f);
                    if (m.f.length > 2 && m.i[0] >= 0 && m.i[0] < actors.size()) pop(actors.get(m.i[0]), m.f[2], headHit);
                }
                break;
            case Msg.KILL: {
                Actor v = actors.get(m.i[0]), k = m.i[1] < 0 ? null : actors.get(m.i[1]);
                feed.addFirst(k == null ? v.name + " gugur di luar zona" : k.name + (m.i[2] == 1 ? "  ◎  " : "  ›  ") + v.name);
                if (feed.size() > 4) feed.removeLast();
                if (k == self) { say("Kamu mengalahkan " + v.name); if (m.i[2] == 1) headshots++; if (v.kind == 1) donKilled = true; }
                if (v == self) { fire = false; ads = false; say("Kamu gugur"); if (k != null) startKillcam(k.id); }
                if (k == self && v != self && onKill != null) onKill.run();
                break;
            }
            case Msg.GOT: if (m.i[0] == self.id) { say("Dapat " + Data.NAME[m.i[1]]); fx.sound(3, .8f); if (m.i[2] >= 0) reload = 0; } break;
            case Msg.ROUND: banner = "RONDE " + m.i[0]; fire = false; ads = false; break;
            case Msg.ROUND_END: banner = m.i[0] < 0 ? "RONDE SERI" : m.i[0] == self.team ? "RONDE DIMENANGKAN" : "RONDE KALAH"; break;
            default: break;
        }
    }
}
