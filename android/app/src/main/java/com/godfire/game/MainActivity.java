package com.godfire.game;

import android.graphics.Typeface;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.media.MediaPlayer;
import android.widget.ImageView;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;

/** Menu, profil (rank, gold, skin), spin, lobby online, dan layar hasil. */
public class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private SharedPreferences prefs;
    private Sfx sfx;
    private MediaPlayer music;
    private ImageView picture(ViewGroup parent, String name, int w, int h) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Art.get(name));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        parent.addView(v, new LinearLayout.LayoutParams(dp(w), dp(h)));
        return v;
    }
    private void applyMusicVolume() { float v = prefs.getFloat("music", .5f) * (inMenu || game == null ? 1 : .45f); if (music != null) music.setVolume(v, v); }
    private int mode = Data.TDM, session;
    private boolean sameTeam, inMenu = true;
    private String code = "";
    private boolean custom, fillBots = true, joining, adminUnlocked;
    private final Cheats cheats = new Cheats();
    private int adminTab, rules;
    private boolean trainingPick;
    private android.speech.tts.TextToSpeech voice;
    private Game game;
    private Room room;
    private GLSurfaceView gl;
    private volatile boolean running;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (android.os.Build.VERSION.SDK_INT >= 28) { // pakai juga area di samping kamera depan
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        prefs = getSharedPreferences("godfire", MODE_PRIVATE);
        if (!prefs.contains("name")) prefs.edit().putString("name", "Player" + (100 + random.nextInt(900))).putInt("gold", 100).apply();
        if (!Art.load(this)) { Toast.makeText(this, "Berkas game rusak atau diubah. Pasang ulang GodFire.", Toast.LENGTH_LONG).show(); finish(); return; }
        sfx = new Sfx(this);
        voice = new android.speech.tts.TextToSpeech(this, status -> {
            if (status != android.speech.tts.TextToSpeech.SUCCESS || voice == null) return;
            voice.setLanguage(new Locale("id", "ID"));
            voice.setPitch(.55f);
        });
        sfx.volume = prefs.getFloat("volume", .7f);
        music = MediaPlayer.create(this, R.raw.music);
        if (music != null) { music.setLooping(true); applyMusicVolume(); }
        ImageView splash = new ImageView(this);
        splash.setImageBitmap(Art.get("splash"));
        splash.setScaleType(ImageView.ScaleType.CENTER_CROP);
        setContentView(splash);
        if (getIntent().getStringExtra("demo") == null) { ui.postDelayed(() -> { if (session == 0) home(); }, 1800); return; }
        home();
        String demo = getIntent().getStringExtra("demo"); // dipakai tes otomatis
        if (demo != null && demo.startsWith("t3")) {
            prefs.edit().putInt("ev0", 6).putInt("ev1", 12).apply();
            if (demo.equals("t3lobi")) home();
            if (demo.equals("t3mode")) modePicker();
            if (demo.equals("t3event")) eventScreen();
        }
        if ("tdm".equals(demo) || "br".equals(demo)) { mode = demo.equals("br") ? Data.BR : Data.TDM; playBots(); }
        else if ("spin".equals(demo)) spinScreen();
        else if ("latihan".equals(demo)) playTraining();
        else if ("online".equals(demo)) playOnline();
        else if ("hud".equals(demo)) hudScreen();
        else if ("set".equals(demo)) settingsScreen();
        else if ("baju".equals(demo)) { spinTab = Data.CHAR; spinScreen(); }
        else if ("gloo".equals(demo)) { spinTab = Data.WALL; spinScreen(); }
        else if ("misi".equals(demo)) missionScreen();
    }

    // ---------- komponen tampilan ----------
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout screen() {
        leave();
        inMenu = false;
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff4a1a05, 0xff0d0f14, 0xff0d0f14}));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(14), dp(10), dp(14), dp(10));
        scroll.addView(col);
        setContentView(scroll);
        immersive();
        return col;
    }
    private TextView text(ViewGroup parent, String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(3), dp(6), dp(3));
        parent.addView(t);
        return t;
    }
    private static GradientDrawable shape(int color, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius); d.setStroke(2, stroke);
        return d;
    }
    private Button button(ViewGroup parent, String label, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setTextSize(primary ? 17 : 14);
        b.setBackground(shape(primary ? 0xffe2520a : 0xff232838, primary ? 0xffffb000 : 0xff3b425a, dp(10)));
        b.setPadding(dp(18), dp(4), dp(18), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(46));
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        parent.addView(b, lp);
        b.setOnClickListener(v -> action.run());
        return b;
    }
    private LinearLayout row(ViewGroup parent) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        parent.addView(r);
        return r;
    }
    private EditText field(ViewGroup parent, String value, String hint, int max) {
        EditText e = new EditText(this);
        e.setText(value); e.setHint(hint); e.setSingleLine(); e.setGravity(Gravity.CENTER);
        e.setTextColor(Color.WHITE); e.setHintTextColor(0xff777f95); e.setTextSize(14);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        e.setBackground(shape(0xff171b26, 0xff3b425a, dp(10)));
        e.setPadding(dp(8), dp(8), dp(8), dp(8));
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        parent.addView(e, new LinearLayout.LayoutParams(dp(220), -2));
        return e;
    }

    // ---------- lobby utama ----------
    private FrameLayout stage() {
        FrameLayout f = new FrameLayout(this);
        ImageView bg = new ImageView(this);
        bg.setImageBitmap(Art.get("lobby_bg"));
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(bg);
        setContentView(f);
        immersive();
        return f;
    }
    private LinearLayout panel(FrameLayout parent, int gravity) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, gravity);
        lp.setMargins(dp(16), dp(10), dp(16), dp(10));
        parent.addView(l, lp);
        return l;
    }
    private void ask(String title, String value, int max, java.util.function.Consumer<String> done) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER);
        EditText e = field(box, value, title, max);
        e.setTextColor(Color.BLACK);
        e.setBackgroundColor(0xffeeeeee);
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("Simpan", (d, w) -> done.accept(e.getText().toString().trim()))
                .setNegativeButton("Batal", null)
                .setOnDismissListener(d -> immersive()).show();
    }
    private void home() {
        leave();
        inMenu = true;
        applyMusicVolume();
        int bonus = Daily.refresh(prefs);
        if (bonus > 0) Toast.makeText(this, "Hadiah login hari ke-" + prefs.getInt("streak", 1) + ": +" + bonus + " gold", Toast.LENGTH_LONG).show();
        refreshWeek();
        FrameLayout f = stage();
        int rp = prefs.getInt("rp", 0);

        int[] look = myLook();
        AvatarView avatar = new AvatarView(this, look[Data.PARTS + prefs.getInt("lobbygun", 0) % Data.GUNS], equipped(Data.CHAR), false);
        avatar.wear(equipped(Data.CHAR), look);
        avatar.emotes = myEmotes();
        FrameLayout.LayoutParams center = new FrameLayout.LayoutParams(dp(300), -1, Gravity.CENTER);
        center.setMargins(0, dp(40), 0, dp(52));
        avatar.pet(equipped(Data.PET), false);
        f.addView(avatar, center);

        // atas: profil di kiri, gold dan pengaturan di kanan, sama lebar
        LinearLayout profile = panel(f, Gravity.TOP | Gravity.LEFT);
        profile.setOrientation(LinearLayout.HORIZONTAL);
        profile.setGravity(Gravity.CENTER_VERTICAL);
        profile.setBackground(glass(false));
        profile.setPadding(dp(10), dp(4), dp(10), dp(4));
        profile.getLayoutParams().width = dp(184);
        profile.getLayoutParams().height = dp(52);
        View badge = new View(this);
        badge.setBackground(new Badge(rp));
        profile.addView(badge, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout who = new LinearLayout(this);
        who.setOrientation(LinearLayout.VERTICAL);
        profile.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        text(who, displayName(), 13, Color.WHITE).setPadding(0, 0, 0, 0);
        text(who, Data.rankLabel(rp), 10, 0xffffd54a).setPadding(0, 0, 0, 0);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(rp % 100);
        bar.getProgressDrawable().setTint(0xffff8a3d);
        LinearLayout.LayoutParams barSize = new LinearLayout.LayoutParams(-1, dp(5));
        barSize.setMargins(dp(10), 0, dp(4), 0);
        who.addView(bar, barSize);
        profile.setOnClickListener(v -> profileScreen());

        LinearLayout wallet = panel(f, Gravity.TOP | Gravity.RIGHT);
        wallet.setOrientation(LinearLayout.HORIZONTAL);
        wallet.setGravity(Gravity.CENTER);
        wallet.getLayoutParams().width = dp(184);
        wallet.getLayoutParams().height = dp(52);
        wallet.setBackground(glass(false));
        TextView coins = text(wallet, "\u25c9 " + prefs.getInt("gold", 0), 16, 0xffffd54a);
        coins.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView gear = pill("\u2699 SETTING", 0xff232a45, 0xffffffff);
        gear.setOnClickListener(v -> settingsScreen());
        LinearLayout.LayoutParams gearSize = new LinearLayout.LayoutParams(dp(92), dp(36));
        gearSize.setMargins(0, 0, dp(8), 0);
        wallet.addView(gear, gearSize);

        LinearLayout title = panel(f, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        TextView logo = text(title, "GODFIRE", 28, 0xffffc107);
        logo.setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
        logo.setShadowLayer(12, 0, 4, 0xff7a1d00);

        // empat tombol di kiri, empat di kanan
        int done = 0;
        for (int i = 0; i < Daily.GOAL.length; i++) if (prefs.getInt("m" + i, 0) >= Daily.GOAL[i]) done++;
        int claim = claimable();
        LinearLayout left = panel(f, Gravity.CENTER_VERTICAL | Gravity.LEFT);
        side(left, claim > 0 ? "EVENT  \u25cf " + claim : "EVENT", 0xffff2d75, this::eventScreen);
        side(left, "MISI  " + done + "/" + Daily.GOAL.length, 0xff00e5ff, this::missionScreen);
        side(left, "RANK", 0xffffc107, this::rankScreen);
        side(left, "PROFIL", 0xff7c6bff, this::profileScreen);
        LinearLayout right = panel(f, Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        side(right, "KARAKTER", 0xffff2d75, () -> { spinTab = Data.HAIR; spinScreen(); });
        side(right, "SENJATA", 0xff00e5ff, () -> { spinTab = Data.GUN; spinScreen(); });
        side(right, "EMOTE", 0xffffc107, () -> { spinTab = Data.EMOTE; spinScreen(); });
        side(right, "PET", 0xff7c6bff, () -> { spinTab = Data.PET; spinScreen(); });

        // bawah: pilih mode (kiri), mulai (tengah), lawan siapa (kanan)
        boolean online = prefs.getBoolean("online", true);
        LinearLayout modeButton = panel(f, Gravity.BOTTOM | Gravity.LEFT);
        bottomCard(modeButton, "MODE  \u25be", trainingPick ? "LATIHAN" : MODE_LABEL[mode],
                Events.goldTimes(today(), mode) > 1 && !trainingPick ? "gold x2 hari ini" : "ketuk untuk ganti", this::modePicker);
        LinearLayout play = panel(f, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        Button go = button(play, "MULAI", true, () -> {
            if (trainingPick) playTraining();
            else if (prefs.getBoolean("online", true)) { custom = false; playOnline(); }
            else playBots();
        });
        go.setTextSize(24);
        go.setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
        GradientDrawable fire = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xffff2d55, 0xffff8a00});
        fire.setCornerRadius(dp(16)); fire.setStroke(dp(2), 0xffffd54a);
        go.setBackground(fire);
        go.getLayoutParams().width = dp(200);
        go.getLayoutParams().height = dp(58);
        android.animation.ObjectAnimator pulse = android.animation.ObjectAnimator.ofPropertyValuesHolder(go,
                android.animation.PropertyValuesHolder.ofFloat("scaleX", 1, 1.04f), android.animation.PropertyValuesHolder.ofFloat("scaleY", 1, 1.04f));
        pulse.setDuration(650); pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE); pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        pulse.start();
        LinearLayout foe = panel(f, Gravity.BOTTOM | Gravity.RIGHT);
        bottomCard(foe, "LAWAN  \u21c4", trainingPick ? "TARGET" : online ? "ONLINE" : "BOT",
                trainingPick ? "tanpa musuh asli" : online ? "bot mengisi yang kosong" : "tanpa internet", () -> {
            if (!trainingPick) prefs.edit().putBoolean("online", !online).apply();
            home();
        });

        // transisi halus saat lobby dibuka
        for (View v : new View[]{left, modeButton}) { v.setTranslationX(-dp(60)); v.setAlpha(0); v.animate().translationX(0).alpha(1).setDuration(260); }
        for (View v : new View[]{right, foe}) { v.setTranslationX(dp(60)); v.setAlpha(0); v.animate().translationX(0).alpha(1).setDuration(260); }
    }
    private static final String[] MODE_LABEL = {"CS 4 VS 4", "BATTLE ROYALE", "1 VS 1", "ZOMBIE"};
    private long today() {
        long now = System.currentTimeMillis();
        return (now + java.util.TimeZone.getDefault().getOffset(now)) / 86400000L;
    }
    private GradientDrawable glass(boolean lit) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                lit ? new int[]{0xee4a1f52, 0xee1b1a3c} : new int[]{0xd9181f3a, 0xd90b0e1c});
        d.setCornerRadius(dp(14));
        d.setStroke(dp(1), lit ? 0xffff2d75 : 0x55a8b8ff);
        return d;
    }
    /** Tombol samping lobby: kaca gelap dengan garis warna. */
    private void side(LinearLayout column, String label, int accent, Runnable action) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(glass(false));
        View stripe = new View(this);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(accent); bar.setCornerRadius(dp(3));
        stripe.setBackground(bar);
        LinearLayout.LayoutParams s = new LinearLayout.LayoutParams(dp(5), dp(22));
        s.setMargins(dp(8), 0, 0, 0);
        box.addView(stripe, s);
        TextView t = text(box, label, 13, Color.WHITE);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        t.setGravity(Gravity.CENTER);
        box.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(132), dp(44));
        lp.setMargins(0, dp(4), 0, dp(4));
        column.addView(box, lp);
    }
    private void bottomCard(LinearLayout card, String head, String value, String about, Runnable action) {
        card.setGravity(Gravity.CENTER);
        card.setBackground(glass(false));
        card.getLayoutParams().width = dp(184);
        card.getLayoutParams().height = dp(58);
        text(card, head, 9, 0xff8fa0d0).setPadding(0, 0, 0, 0);
        TextView v = text(card, value, 16, Color.WHITE);
        v.setTypeface(null, android.graphics.Typeface.BOLD);
        v.setPadding(0, 0, 0, 0);
        text(card, about, 9, 0xffffd54a).setPadding(0, 0, 0, 0);
        card.setOnClickListener(x -> action.run());
    }
    /** Satu layar untuk semua mode: lima kartu sejajar, sekali ketuk langsung terpilih. */
    private void modePicker() {
        inMenu = false;
        FrameLayout f = stage();
        View shade = new View(this);
        shade.setBackgroundColor(0xcc05060c);
        f.addView(shade);
        LinearLayout all = panel(f, Gravity.CENTER);
        all.setGravity(Gravity.CENTER);
        text(all, "PILIH MODE", 22, 0xffffc107);
        LinearLayout cards = row(all);
        int[] modes = {Data.TDM, Data.BR, Data.DUEL, Data.ZOMBIE, Data.TDM};
        String[] names = {"CS\n4 VS 4", "BATTLE\nROYALE", "DUEL\n1 VS 1", "ZOMBIE\nMAFIA", "LATIHAN\nBIDIK"};
        String[] about = {"beli senjata\nmenang 4 ronde", "16 pemain\nlooting + bos", "satu lawan satu\nmenang 3 ronde", "4 pemain\n5 gelombang", "target bergerak\nsemua senjata"};
        for (int i = 0; i < 5; i++) {
            final int m = modes[i];
            final boolean practice = i == 4;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setBackground(glass(trainingPick == practice && (practice || mode == m)));
            TextView n = text(card, names[i], 17, Color.WHITE);
            n.setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
            text(card, about[i], 10, 0xffc8cede);
            if (!practice && Events.goldTimes(today(), m) > 1) text(card, "GOLD x2", 11, 0xffffd54a);
            card.setOnClickListener(v -> { trainingPick = practice; mode = m; home(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(128), dp(156));
            lp.setMargins(dp(4), dp(6), dp(4), dp(10));
            cards.addView(card, lp);
        }
        LinearLayout more = row(all);
        button(more, "CUSTOM ROOM", false, this::customScreen);
        int chosen = prefs.getInt("bot", -1);
        button(more, "Level bot: " + (chosen < 0 ? "Otomatis" : botName(chosen)), false, () -> {
            prefs.edit().putInt("bot", chosen >= 6 ? -1 : chosen + 1).apply();
            modePicker();
        });
        button(more, "Tutup", false, this::home);
    }
    private static String botName(int t) { return t == 0 ? "Pemula" : Data.RANKS[t]; }

    // ---------- event ----------
    private void refreshWeek() {
        long week = Events.week(today());
        if (prefs.getLong("ev_week", -1) == week) return;
        SharedPreferences.Editor e = prefs.edit().putLong("ev_week", week);
        for (int i = 0; i < Events.WEEK_GOAL.length; i++) e.remove("ev" + i).remove("evc" + i);
        e.apply();
    }
    private void recordEvents(boolean win, int kills, int headshots) {
        refreshWeek();
        int[] add = {win ? 1 : 0, kills, headshots};
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < add.length; i++) e.putInt("ev" + i, prefs.getInt("ev" + i, 0) + add[i]);
        e.apply();
    }
    private boolean newYearOpen() {
        Calendar c = Calendar.getInstance();
        int month = c.get(Calendar.MONTH) + 1;
        return Events.newYear(month, c.get(Calendar.DAY_OF_MONTH)) && prefs.getInt("evny", 0) != Events.season(c.get(Calendar.YEAR), month);
    }
    private int claimable() {
        int n = newYearOpen() ? 1 : 0;
        for (int i = 0; i < Events.WEEK_GOAL.length; i++) if (prefs.getInt("ev" + i, 0) >= Events.WEEK_GOAL[i] && !prefs.getBoolean("evc" + i, false)) n++;
        return n;
    }
    private void addGold(int n) { prefs.edit().putInt("gold", prefs.getInt("gold", 0) + n).apply(); }
    /** Beri barang; kalau sudah punya diganti gold. */
    private String reward(int skin) {
        if (has(skin)) { addGold(Events.WEEK_GOLD); return Events.WEEK_GOLD + " gold (barang sudah punya)"; }
        grant(skin, 0);
        return Data.SKINS[skin].name;
    }
    private void eventScreen() {
        LinearLayout c = screen();
        refreshWeek();
        long day = today(), week = Events.week(day);
        text(c, "EVENT", 26, 0xffffc107).setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
        Calendar now = Calendar.getInstance();
        int month = now.get(Calendar.MONTH) + 1;
        if (Events.newYear(month, now.get(Calendar.DAY_OF_MONTH))) {
            boolean open = newYearOpen();
            int season = Events.season(now.get(Calendar.YEAR), month);
            eventCard(c, "TAHUN BARU " + season, "Hadiah sekali: " + Events.NEW_YEAR_ITEM + " + " + Events.NEW_YEAR_GOLD + " gold (sampai 10 Januari)",
                    open ? "KLAIM" : "SUDAH DIKLAIM", open, () -> {
                        String got = Events.NEW_YEAR_ITEM;
                        for (int i = 0; i < Data.SKINS.length; i++) if (Data.SKINS[i].name.equals(Events.NEW_YEAR_ITEM)) got = reward(i);
                        addGold(Events.NEW_YEAR_GOLD);
                        prefs.edit().putInt("evny", season).apply();
                        Toast.makeText(this, "Dapat " + got + " + " + Events.NEW_YEAR_GOLD + " gold!", Toast.LENGTH_LONG).show();
                        eventScreen();
                    });
        }
        eventCard(c, "GOLD x2", Events.weekend(day) ? "Akhir pekan: semua mode gold ganda!" : "Hari ini gold ganda di " + MODE_LABEL[Events.modeOfDay(day)] + ". Sabtu-Minggu semua mode.",
                "AKTIF", false, null);
        for (int i = 0; i < Events.WEEK_GOAL.length; i++) {
            final int k = i, item = i == 0 ? -1 : Events.weekItem(week, i);
            int have = Math.min(Events.WEEK_GOAL[i], prefs.getInt("ev" + i, 0));
            boolean taken = prefs.getBoolean("evc" + i, false), ready = !taken && have >= Events.WEEK_GOAL[i];
            eventCard(c, "MISI MINGGUAN  \u00b7  sisa " + Events.daysLeft(day) + " hari",
                    Events.WEEK_TEXT[i] + "  (" + have + "/" + Events.WEEK_GOAL[i] + ")\nHadiah: "
                            + (item < 0 ? Events.WEEK_GOLD + " gold" : Data.SKINS[item].name + " [" + Data.KIND_NAME[Data.SKINS[item].kind] + "]"),
                    taken ? "SUDAH DIKLAIM" : ready ? "KLAIM" : "BELUM", ready, () -> {
                        String got;
                        if (item < 0) { addGold(Events.WEEK_GOLD); got = Events.WEEK_GOLD + " gold"; }
                        else got = reward(item);
                        prefs.edit().putBoolean("evc" + k, true).apply();
                        Toast.makeText(this, "Dapat " + got + "!", Toast.LENGTH_LONG).show();
                        eventScreen();
                    });
        }
        button(c, "Kembali", false, this::home);
    }
    private void eventCard(LinearLayout parent, String head, String body, String action, boolean enabled, Runnable run) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(glass(enabled));
        card.setPadding(dp(14), dp(8), dp(10), dp(8));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView h = text(words, head, 13, 0xffff8ab0);
        h.setGravity(Gravity.LEFT);
        h.setTypeface(null, android.graphics.Typeface.BOLD);
        text(words, body, 13, Color.WHITE).setGravity(Gravity.LEFT);
        TextView b = pill(action, enabled ? 0xffff2d75 : 0xff2a3050, enabled ? 0xffffffff : 0xff9aa6c8);
        if (enabled) b.setOnClickListener(v -> run.run());
        card.addView(b, new LinearLayout.LayoutParams(dp(128), dp(38)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(520), -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        parent.addView(card, lp);
    }

    private void profileScreen() {
        LinearLayout c = screen();
        int rp = prefs.getInt("rp", 0), games = prefs.getInt("games", 0), wins = prefs.getInt("wins", 0);
        text(c, "PROFIL", 24, 0xffffc107);
        View badge = new View(this);
        badge.setBackground(new Badge(rp));
        c.addView(badge, new LinearLayout.LayoutParams(dp(84), dp(84)));
        text(c, displayName(), 20, Color.WHITE);
        text(c, Data.rankLabel(rp), 15, 0xffff8a3d);
        text(c, "Pertandingan " + games + "  ·  Menang " + wins + "  ·  " + (games == 0 ? 0 : wins * 100 / games) + "%", 14, Color.WHITE);
        text(c, "Gold " + prefs.getInt("gold", 0) + "  ·  Prestige " + prefs.getInt("prestige", 0), 14, 0xffffd54a);
        button(c, "Ganti nama", false, () -> ask("Nama pemain", prefs.getString("name", ""), 14, n -> {
            if (!n.isEmpty()) prefs.edit().putString("name", n).apply();
            profileScreen();
        }));
        button(c, "Kembali", true, this::home);
        text(c, "RIWAYAT PERTANDINGAN", 16, 0xffffc107);
        java.text.SimpleDateFormat date = new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.US);
        String saved = prefs.getString("history", "");
        if (saved.isEmpty()) text(c, "Belum ada pertandingan.", 13, 0xffaab2c5);
        else for (String line : saved.split("\n")) {
            String[] h = line.split(";");
            if (h.length < 6) continue;
            int points = Integer.parseInt(h[5]);
            text(c, date.format(new java.util.Date(Long.parseLong(h[0]))) + "  ·  " + h[1] + "  ·  " + h[2] + "  ·  " + h[3] + " kill / " + h[4] + " mati  ·  " + (points >= 0 ? "+" : "") + points + " RP",
                    13, h[2].equals("MENANG") ? 0xff7dffa0 : Color.WHITE);
        }
    }
    private void rankScreen() {
        LinearLayout c = screen();
        int rp = prefs.getInt("rp", 0), tier = Data.rankIndex(rp);
        text(c, "RANK", 24, 0xffffc107);
        text(c, "Sekarang: " + Data.rankLabel(rp) + "  (" + rp + " RP)", 15, 0xffff8a3d);
        for (int i = 0; i < Data.RANKS.length; i++)
            text(c, (i == tier ? "\u25b6  " : "") + Data.RANKS[i], 15, i == tier ? 0xffffd54a : i < tier ? Color.WHITE : 0xff777f95);
        text(c, "Menang menambah RP, kalah menguranginya. Latihan dan Zombie tidak mengubah rank.", 12, 0xffaab2c5);
        button(c, "Kembali", true, this::home);
    }
    private void playTraining() {
        custom = false;
        leave();
        List<String[]> humans = new ArrayList<>();
        humans.add(me(""));
        Game g = new Game(Data.TDM, random.nextInt(), humans, 0, false, null);
        g.startTraining();
        start(g);
    }
    private void customScreen() {
        LinearLayout c = screen();
        inMenu = false;
        text(c, "CUSTOM ROOM", 24, 0xffffc107);
        LinearLayout modes = row(c);
        button(modes, "1 VS 1", mode == Data.DUEL, () -> { mode = Data.DUEL; customScreen(); });
        button(modes, "4 VS 4", mode == Data.TDM, () -> { mode = Data.TDM; customScreen(); });
        button(modes, "BATTLE ROYALE", mode == Data.BR, () -> { mode = Data.BR; customScreen(); });
        button(modes, "ZOMBIE", mode == Data.ZOMBIE, () -> { mode = Data.ZOMBIE; customScreen(); });
        EditText box = field(c, code, "Kode room", 8);
        CheckBox bots = new CheckBox(this);
        bots.setText("Isi slot kosong dengan bot"); bots.setTextColor(Color.WHITE); bots.setChecked(fillBots);
        bots.setOnCheckedChangeListener((v, on) -> fillBots = on);
        c.addView(bots, new LinearLayout.LayoutParams(-2, -2));
        String[] ruleNames = {"Khusus sniper", "Nyawa 200%", "Gravitasi rendah (lompat tinggi)"};
        for (int i = 0; i < 3; i++) {
            final int bit = 1 << i;
            CheckBox rb = new CheckBox(this);
            rb.setText(ruleNames[i]); rb.setTextColor(Color.WHITE); rb.setChecked((rules & bit) != 0);
            rb.setOnCheckedChangeListener((v, on) -> rules = on ? rules | bit : rules & ~bit);
            c.addView(rb, new LinearLayout.LayoutParams(-2, -2));
        }
        LinearLayout r = row(c);
        java.util.function.Consumer<Boolean> go = join -> {
            code = box.getText().toString().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (code.isEmpty()) {
                if (join) { Toast.makeText(this, "Isi kode room temanmu dulu", Toast.LENGTH_SHORT).show(); return; }
                for (int i = 0; i < 5; i++) code += "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".charAt(random.nextInt(32));
            }
            custom = true; joining = join;
            playOnline();
        };
        button(r, "BUAT ROOM", true, () -> go.accept(false));
        button(r, "GABUNG", true, () -> go.accept(true));
        button(r, "Kembali", false, this::home);
        text(c, "Buat: bagikan kodenya ke teman. Gabung: isi kode dari teman.", 12, 0xffaab2c5);
    }

    private void slider(ViewGroup parent, String label, String key, float def, float min, float max) {
        LinearLayout r = row(parent);
        TextView t = text(r, "", 14, Color.WHITE);
        t.setMinWidth(dp(200));
        SeekBar s = new SeekBar(this);
        r.addView(s, new LinearLayout.LayoutParams(dp(260), dp(40)));
        s.setMax(100);
        float value = prefs.getFloat(key, def);
        s.setProgress(Math.round((value - min) / (max - min) * 100));
        t.setText(String.format(Locale.US, "%s: %.2f", label, value));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int p, boolean user) {
                float v = min + (max - min) * p / 100f;
                prefs.edit().putFloat(key, v).apply();
                t.setText(String.format(Locale.US, "%s: %.2f", label, v));
                if (key.equals("volume")) sfx.volume = v;
                if (key.equals("music")) applyMusicVolume();
            }
            public void onStartTrackingTouch(SeekBar bar) { }
            public void onStopTrackingTouch(SeekBar bar) { }
        });
    }
    private void check(ViewGroup parent, String label, String key, boolean def) {
        CheckBox b = new CheckBox(this);
        b.setText(label); b.setTextColor(Color.WHITE); b.setChecked(prefs.getBoolean(key, def));
        b.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
        parent.addView(b, new LinearLayout.LayoutParams(-2, -2));
    }
    private void settingsScreen() {
        LinearLayout c = screen();
        text(c, "PENGATURAN", 22, Color.WHITE);
        button(c, "ATUR HUD (geser & ukuran tombol)", true, this::hudScreen);
        LinearLayout quality = row(c);
        text(quality, "Grafis  ", 14, Color.WHITE);
        String[] levels = {"RENDAH", "SEDANG", "TINGGI"};
        for (int i = 0; i < 3; i++) {
            final int level = i;
            button(quality, levels[i], prefs.getInt("gfx", 2) == i, () -> { prefs.edit().putInt("gfx", level).apply(); settingsScreen(); });
        }
        slider(c, "Sensitivitas", "sens", 1, .2f, 3);
        slider(c, "Sensitivitas scope", "ads", 1, .2f, 3);
        check(c, "Aim lengket (geser ke atas = bidik kepala)", "assist", true);
        slider(c, "Kekuatan aim", "assist_power", .7f, .2f, 1);
        check(c, "Tembak otomatis saat membidik musuh", "autofire", true);
        check(c, "Balik arah atas/bawah", "invert", false);
        check(c, "Suara karakter saat kill", "voice", true);
        if (prefs.getInt("rp", 0) >= 600) button(c, "PRESTIGE: ulang rank, dapat mahkota", false, () ->
                new AlertDialog.Builder(this).setMessage("Rank kembali ke Bronze dan namamu dapat mahkota permanen. Lanjut?")
                        .setPositiveButton("Prestige", (d, w) -> {
                            prefs.edit().putInt("rp", 0).putInt("prestige", prefs.getInt("prestige", 0) + 1).apply();
                            home();
                        }).setNegativeButton("Batal", null).setOnDismissListener(d -> immersive()).show());
        slider(c, "Kejelasan tombol", "hud_alpha", 1, .3f, 1.8f);
        slider(c, "Volume efek", "volume", .7f, 0, 1);
        slider(c, "Volume musik", "music", .5f, 0, 1);
        button(c, "Simpan & Kembali", true, this::home);
    }
    private void hudScreen() {
        leave();
        inMenu = false;
        FrameLayout f = new FrameLayout(this);
        HudEditor editor = new HudEditor(this, prefs);
        f.addView(editor);
        LinearLayout bar = panel(f, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        LinearLayout r = row(bar);
        button(r, "Kecilkan", false, () -> editor.resize(-.1f));
        button(r, "Besarkan", false, () -> editor.resize(.1f));
        button(r, "Reset", false, editor::reset);
        button(r, "Selesai", true, this::settingsScreen);
        setContentView(f);
        immersive();
    }

    // ---------- misi harian ----------
    private void missionScreen() {
        LinearLayout c = screen();
        Daily.refresh(prefs);
        text(c, "MISI HARIAN", 24, 0xffffc107);
        text(c, "Login hari ke-" + prefs.getInt("streak", 1) + "  ·  Gold " + prefs.getInt("gold", 0), 14, 0xffffd54a);
        for (int i = 0; i < Daily.GOAL.length; i++) {
            int have = Math.min(Daily.GOAL[i], prefs.getInt("m" + i, 0));
            boolean done = have >= Daily.GOAL[i];
            text(c, (done ? "\u2714 " : "\u25cb ") + Daily.TEXT[i] + "   " + have + "/" + Daily.GOAL[i] + "   +" + Daily.GOLD[i] + " gold", 15, done ? 0xff7dffa0 : Color.WHITE);
        }
        text(c, "Misi berganti tiap hari. Gold masuk otomatis.", 12, 0xffaab2c5);
        button(c, "Kembali", true, this::home);
    }

    // ---------- spin & koleksi ----------
    private Set<String> owned() { return new HashSet<>(Arrays.asList(prefs.getString("owned", "").split(","))); }
    private int equipped(int kind) { return prefs.getInt("equip" + kind, -1); }
    private int spinTab = Data.HAIR, spinGun = 0; // jenis barang dan senjata yang sedang dibuka
    private static final int[] SPIN_KINDS = {Data.HAIR, Data.HAT, Data.CHAR, Data.PANTS, Data.SHOES, Data.FACE, Data.BAG, Data.GLOVES, Data.GUN, Data.EMOTE, Data.WALL, Data.PET};

    // ---------- lemari ----------
    private Set<String> set(String key) {
        Set<String> out = new HashSet<>(Arrays.asList(prefs.getString(key, "").split(",")));
        out.remove("");
        return out;
    }
    /** Versi lama menyimpan satu skin untuk semua senjata; pindahkan ke Pistol. */
    private void migrateGuns() {
        if (prefs.getBoolean("gunMigrated", false)) return;
        Set<String> guns = new HashSet<>();
        for (String id : owned()) if (!id.isEmpty() && Data.isKind(Integer.parseInt(id), Data.GUN)) guns.add(id);
        prefs.edit().putString("gunown_0", String.join(",", guns)).putInt("gunequip_0", equipped(Data.GUN)).putBoolean("gunMigrated", true).apply();
    }
    private int[] myLook() {
        migrateGuns();
        int[] look = Data.emptyLook();
        for (int part = 0; part < Data.PARTS; part++) look[part] = equipped(Data.HAIR + part);
        for (int g = 0; g < Data.GUNS; g++) look[Data.PARTS + g] = prefs.getInt("gunequip_" + g, -1);
        return Data.cleanLook(look, 0);
    }
    private int[] myEmotes() {
        Set<String> have = owned();
        for (int id : Data.freeEmotes()) have.add(String.valueOf(id));
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < Data.SKINS.length; i++) if (Data.SKINS[i].kind == Data.EMOTE && have.contains(String.valueOf(i))) out.add(i);
        int[] a = new int[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }
    private boolean has(int skin) {
        if (Data.SKINS[skin].kind == Data.GUN) return set("gunown_" + spinGun).contains(String.valueOf(skin));
        if (Data.SKINS[skin].kind == Data.EMOTE) for (int id : Data.freeEmotes()) if (id == skin) return true;
        return owned().contains(String.valueOf(skin));
    }
    /** Simpan hadiah; skin senjata masuk ke senjata gun. */
    private void grant(int skin, int gun) {
        String key = Data.SKINS[skin].kind == Data.GUN ? "gunown_" + gun : "owned";
        Set<String> have = set(key);
        have.add(String.valueOf(skin));
        prefs.edit().putString(key, String.join(",", have)).apply();
    }
    private int worn(int kind) { return kind == Data.GUN ? prefs.getInt("gunequip_" + spinGun, -1) : equipped(kind); }

    /** Model 3D untuk satu barang: memperagakan barang itu di karakter pemain. */
    private AvatarView model(int skin, boolean card) {
        Data.Skin s = Data.SKINS[skin];
        AvatarView view = new AvatarView(this, -1, -1, true);
        int[] look = Data.emptyLook();
        if (s.kind >= Data.HAIR && s.kind <= Data.GLOVES) look[s.kind - Data.HAIR] = skin;
        dress(view, s.kind, skin, look);
        if (!card && s.kind == Data.EMOTE) view.show(skin);
        return view;
    }
    private void dress(AvatarView view, int kind, int skin, int[] look) {
        view.wear(kind == Data.CHAR ? skin : equipped(Data.CHAR), look);
        view.focus(kind == Data.HAIR || kind == Data.HAT || kind == Data.FACE ? 1 : kind == Data.SHOES ? 2 : kind == Data.BAG ? 3 : kind == Data.GLOVES ? 4 : 0);
        if (kind == Data.EMOTE) view.hold(skin);
        if (kind == Data.PET) view.pet(skin, true);
    }

    private AvatarView stageView;
    private void spinScreen() {
        leave();
        inMenu = false;
        migrateGuns();
        LinearLayout root = new LinearLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xff1b1140, 0xff0b0e1a, 0xff2a0d1c}));
        root.setPadding(dp(8), dp(6), dp(8), dp(6));
        setContentView(root);
        immersive();

        // kiri: kategori
        LinearLayout cats = new LinearLayout(this);
        cats.setOrientation(LinearLayout.VERTICAL);
        ScrollView catScroll = new ScrollView(this);
        catScroll.addView(cats);
        root.addView(catScroll, new LinearLayout.LayoutParams(dp(104), -1));
        chip(cats, "\u2039  LOBBY", 0xff2b3150, this::home);
        TextView selected = null;
        for (int kind : SPIN_KINDS) {
            TextView t = chip(cats, Data.KIND_NAME[kind], spinTab == kind ? 0xffff2d75 : 0xff171c30, () -> { spinTab = kind; spinScreen(); });
            if (spinTab == kind) selected = t;
        }
        final View focus = selected;
        if (focus != null) catScroll.post(() -> catScroll.scrollTo(0, Math.max(0, focus.getTop() - dp(120))));

        // tengah: pratinjau dan tombol putar
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(mid, new LinearLayout.LayoutParams(dp(220), -1));
        TextView title = text(mid, "Gold " + prefs.getInt("gold", 0), 18, 0xffffd54a);
        final int kind = spinTab;
        ImageView reel = null;
        AvatarView big = null;
        LinearLayout.LayoutParams stageSize = new LinearLayout.LayoutParams(dp(200), 0, 1);
        if (kind == Data.GUN || kind == Data.WALL) {
            reel = new ImageView(this);
            reel.setImageBitmap(Art.get(worn(kind) >= 0 ? "skin_" + worn(kind) : "splash"));
            mid.addView(reel, stageSize);
        } else {
            int now = kind == Data.EMOTE ? Data.freeEmotes()[0] : equipped(kind);
            big = new AvatarView(this, -1, equipped(Data.CHAR), true);
            big.wear(equipped(Data.CHAR), myLook());
            if (kind == Data.PET) big.pet(Math.max(Data.firstPet(), now), true);
            if (kind == Data.EMOTE) big.show(now);
            if (kind == Data.BAG) big.focus(3);
            mid.addView(big, stageSize);
        }
        final ImageView card = reel;
        final AvatarView wearer = big;
        stageView = big;
        TextView prizeName = text(mid, kind == Data.GUN ? "Skin untuk " + Data.NAME[spinGun] : "Putar untuk dapat " + Data.KIND_NAME[kind].toLowerCase(), 14, Color.WHITE);
        boolean[] busy = {false};
        final int screenId = session;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        TextView[] msg = {null};
        button(mid, "PUTAR  \u00b7  " + Data.SPIN_COST + " gold", true, () -> {
            if (busy[0]) return;
            int gold = prefs.getInt("gold", 0);
            if (gold < Data.SPIN_COST) { msg[0].setText("Gold kurang. Menangkan pertandingan dulu."); return; }
            busy[0] = true;
            int roll = random.nextInt(100), rarity = 0;
            while (rarity < 3 && roll >= Data.RARITY_WEIGHT[rarity]) roll -= Data.RARITY_WEIGHT[rarity++];
            List<Integer> pool = new ArrayList<>(), any = new ArrayList<>();
            for (int i = 0; i < Data.SKINS.length; i++) {
                if (Data.SKINS[i].kind != kind) continue;
                any.add(i);
                if (Data.SKINS[i].rarity == rarity) pool.add(i);
            }
            if (pool.isEmpty()) pool = any;
            int prize = pool.get(random.nextInt(pool.size())), gun = spinGun;
            boolean dup = has(prize);
            // hadiah disimpan dulu, animasi hanya tampilan
            prefs.edit().putInt("gold", gold - Data.SPIN_COST + (dup ? Data.DUP_REFUND : 0)).apply();
            grant(prize, gun);
            title.setText("Gold " + (gold - Data.SPIN_COST));
            int[] n = {0};
            ui.post(new Runnable() {
                public void run() {
                    if (screenId != session || title.getWindowToken() == null) return;
                    n[0]++;
                    int shown = n[0] < 22 ? any.get(random.nextInt(any.size())) : prize;
                    Data.Skin s = Data.SKINS[shown];
                    if (wearer == null) card.setImageBitmap(Art.get("skin_" + shown));
                    else if (kind == Data.EMOTE) wearer.show(shown);
                    else {
                        int[] look = myLook();
                        if (kind >= Data.HAIR && kind <= Data.GLOVES) look[kind - Data.HAIR] = shown;
                        dress(wearer, kind, shown, look);
                    }
                    prizeName.setText(s.name + " \u00b7 " + Data.RARITY[s.rarity]);
                    prizeName.setTextColor(Data.RARITY_COLOR[s.rarity]);
                    sfx.sound(3, .6f);
                    if (n[0] < 22) { ui.postDelayed(this, 50 + n[0] * n[0] / 2); return; }
                    busy[0] = false;
                    sfx.sound(2, 1);
                    msg[0].setText(dup ? "Sudah punya, kembali " + Data.DUP_REFUND + " gold." : "Dapat baru! Ketuk di kanan untuk memakai.");
                    title.setText("Gold " + prefs.getInt("gold", 0));
                    inventory(grid);
                }
            });
        });
        msg[0] = text(mid, "Biasa 60% \u00b7 Langka 28% \u00b7 Epik 10% \u00b7 Legenda 2%", 10, 0xffaab2c5);

        // kanan: koleksi
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        root.addView(right, new LinearLayout.LayoutParams(0, -1, 1));
        if (kind == Data.GUN) { // tiap senjata punya koleksi sendiri
            HorizontalScrollView across = new HorizontalScrollView(this);
            LinearLayout guns = new LinearLayout(this);
            across.addView(guns);
            right.addView(across, new LinearLayout.LayoutParams(-1, -2));
            View chosen = null;
            for (int g = 0; g < Data.GUNS; g++) {
                if (!Data.isGun(g)) continue;
                final int gun = g;
                TextView t = pill(Data.NAME[g], spinGun == g ? 0xff00b8d4 : 0xff1c2138, 0xffffffff);
                t.setPadding(dp(14), 0, dp(14), 0);
                t.setOnClickListener(v -> { spinGun = gun; spinScreen(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
                lp.setMargins(dp(3), 0, dp(3), dp(4));
                guns.addView(t, lp);
                if (spinGun == g) chosen = t;
            }
            final View show = chosen;
            if (show != null) across.post(() -> across.scrollTo(Math.max(0, show.getLeft() - dp(80)), 0));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);
        right.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        inventory(grid);
    }
    private TextView chip(LinearLayout parent, String label, int fill, Runnable action) {
        TextView t = pill(label, fill, 0xffffffff);
        t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(36));
        lp.setMargins(0, dp(2), dp(6), dp(2));
        parent.addView(t, lp);
        return t;
    }
    private void inventory(LinearLayout list) {
        list.removeAllViews();
        LinearLayout r = null;
        int shown = 0;
        for (int i = 0; i < Data.SKINS.length; i++) {
            Data.Skin s = Data.SKINS[i];
            if (s.kind != spinTab) continue;
            if (shown++ % 3 == 0) {
                r = new LinearLayout(this);
                list.addView(r, new LinearLayout.LayoutParams(-1, -2));
            }
            final int id = i;
            boolean got = has(i), used = s.kind != Data.EMOTE && worn(s.kind) == i;
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(dp(3), dp(3), dp(3), dp(3));
            box.setBackground(shape(used ? 0xff6a4a08 : 0xff141a2c, used ? 0xffffb000 : s.color, dp(12)));
            if (s.kind == Data.GUN || s.kind == Data.WALL) {
                ImageView art = new ImageView(this);
                art.setImageBitmap(Art.get("skin_" + i));
                art.setAlpha(got ? 1f : .35f);
                box.addView(art, new LinearLayout.LayoutParams(-1, dp(70)));
            } else {
                AvatarView art = model(i, true);
                art.setAlpha(got ? 1f : .4f);
                box.addView(art, new LinearLayout.LayoutParams(-1, dp(96)));
            }
            text(box, s.name, 11, Color.WHITE);
            text(box, used ? "DIPAKAI" : !got ? "terkunci" : s.kind == Data.EMOTE ? "punya" : "ketuk = pakai", 10, Data.RARITY_COLOR[s.rarity]);
            box.setOnClickListener(v -> {
                if (!has(id)) return;
                if (Data.SKINS[id].kind == Data.EMOTE) { // coba di panggung tengah
                    if (stageView != null) stageView.show(id);
                    return;
                }
                if (spinTab == Data.GUN) prefs.edit().putInt("gunequip_" + spinGun, used ? -1 : id).putInt("lobbygun", spinGun).apply();
                else prefs.edit().putInt("equip" + Data.SKINS[id].kind, used ? -1 : id).apply();
                inventory(list);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            r.addView(box, lp);
        }
        for (; r != null && r.getChildCount() < 3; ) r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
    }

    // ---------- main ----------
    private String displayName() { return (prefs.getInt("prestige", 0) > 0 ? "\u265b " : "") + prefs.getString("name", "Player"); }
    private String[] me(String netId) {
        return new String[]{displayName(), "-1", String.valueOf(equipped(Data.CHAR)), netId, String.valueOf(equipped(Data.PET)), Data.encodeLook(myLook())};
    }
    private int tier() {
        int chosen = prefs.getInt("bot", -1);
        if (chosen >= 0) return chosen;
        return prefs.getInt("games", 0) < 3 ? 0 : Data.rankIndex(prefs.getInt("rp", 0)); // 3 game pertama lawan pemula
    }
    private void playBots() {
        custom = false;
        leave();
        List<String[]> humans = new ArrayList<>();
        humans.add(me(""));
        start(new Game(mode, random.nextInt(), humans, tier(), false, null));
    }

    /** Ruang tunggu online dengan slot pemain. */
    private void lobby(String status, List<String> players, Runnable startNow) {
        FrameLayout f = stage();
        View dim = new View(this);
        dim.setBackgroundColor(0xaa080a12);
        f.addView(dim);
        LinearLayout c = panel(f, Gravity.CENTER);
        c.getLayoutParams().width = -1; // selebar layar supaya semua slot muat
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        boolean br = mode == Data.BR;
        text(c, Data.MODE_NAME[mode], 24, 0xffffc107).setTypeface(null, android.graphics.Typeface.BOLD_ITALIC);
        text(c, status, 14, Color.WHITE);
        int slots = Data.players(mode), columns = br ? 8 : mode == Data.DUEL ? 2 : 4;
        LinearLayout line = null;
        for (int i = 0; i < slots; i++) {
            if (i % columns == 0) line = row(c);
            boolean taken = i < players.size();
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setBackground(shape(taken ? 0xee1d3a6e : 0x99171b26, taken ? 0xff6db8ff : 0xff3b425a, dp(10)));
            ImageView face = picture(card, "icon", br ? 32 : 46, br ? 32 : 46);
            face.setImageResource(R.drawable.icon); // ikon aplikasi, bukan bagian gambar terkunci
            face.setAlpha(taken ? 1f : .2f);
            text(card, taken ? players.get(i) : "Kosong", br ? 10 : 13, taken ? Color.WHITE : 0xff777f95).setSingleLine();
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(br ? 70 : 130), dp(br ? 62 : 82));
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            line.addView(card, lp);
        }
        if (startNow != null && mode == Data.TDM && (!custom || fillBots)) {
            CheckBox box = new CheckBox(this);
            box.setText("Semua pemain satu tim"); box.setTextColor(Color.WHITE); box.setChecked(sameTeam);
            box.setOnCheckedChangeListener((v, on) -> sameTeam = on);
            c.addView(box, new LinearLayout.LayoutParams(-2, -2));
        }
        LinearLayout r = row(c);
        if (startNow != null) button(r, "MULAI SEKARANG", true, startNow);
        button(r, "Keluar", false, this::home);
    }

    private void playOnline() {
        leave();
        inMenu = false;
        final int my = session;
        final int wanted = mode;
        final String roomCode = custom ? code : "";
        final boolean join = custom && joining, make = custom && !joining;
        final String[] info = me("");
        lobby(make ? "Membuat room..." : join ? "Mencari room " + roomCode + "..." : "Mencari pemain global...", Collections.singletonList(info[0]), null);
        new Thread(() -> {
            try {
                Msg hello = new Msg(Msg.HELLO).s(info[0], info[5]).i(Integer.parseInt(info[1]), Integer.parseInt(info[2]), Integer.parseInt(info[4]));
                Room room1 = Room.find(wanted, roomCode, hello, !make, !join);
                int got = wanted;
                for (int other = 0; room1 == null && other < 4; other++) { // mungkin modenya beda
                    if (other == wanted) continue;
                    got = other;
                    room1 = Room.find(got, roomCode, hello, true, false);
                }
                final Room found = room1;
                final int foundMode = got;
                ui.post(() -> {
                    if (my != session) { if (found != null) found.close(); return; }
                    if (found == null) { lobby("Room " + roomCode + " tidak ditemukan atau penuh.", new ArrayList<>(), null); return; }
                    mode = foundMode;
                    room = found;
                    if (found.host) hostLobby(my, roomCode); else clientLobby(my);
                });
            } catch (Exception e) {
                ui.post(() -> { if (my == session) lobby("Tidak bisa tersambung online. Cek internet, atau kembali dan pilih LAWAN BOT.", new ArrayList<>(), null); });
            }
        }).start();
    }
    private void hostLobby(int my, String roomCode) {
        List<String[]> humans = new ArrayList<>();
        humans.add(me(""));
        int capacity = Data.players(mode);
        int[] ticks = {0};
        boolean[] started = {false};
        Runnable[] begin = new Runnable[1];
        Runnable redraw = () -> {
            List<String> names = new ArrayList<>();
            for (String[] h : humans) names.add(h[0]);
            lobby(roomCode.isEmpty() ? "Menunggu pemain... mulai dalam " + Math.max(0, 20 - ticks[0] / 5) + " dtk (slot kosong diisi bot)"
                    : "KODE: " + roomCode + " · " + (fillBots ? "slot kosong diisi bot" : "tanpa bot, minimal 2 pemain") + " · tekan Mulai", names, begin[0]);
        };
        begin[0] = () -> {
            if (my != session || started[0]) return;
            boolean bots = !custom || fillBots;
            if (!bots && humans.size() < 2 && mode != Data.ZOMBIE) { Toast.makeText(this, "Tanpa bot butuh minimal 2 pemain", Toast.LENGTH_SHORT).show(); return; }
            started[0] = true;
            Game g = new Game(mode, random.nextInt(), humans, tier(), bots && mode == Data.TDM && sameTeam, room, bots, custom ? rules : 0);
            for (int i = 1; i < humans.size(); i++) {
                Msg m = g.startMsg(i);
                m.to = humans.get(i)[3];
                room.send(m);
            }
            start(g);
        };
        redraw.run();
        ui.post(new Runnable() {
            public void run() {
                if (my != session || started[0]) return;
                boolean changed = false;
                for (Msg m; (m = room.inbox.poll()) != null; ) {
                    String id = m.from;
                    if (m.type == Msg.LEAVE) changed |= humans.removeIf(h -> h[3].equals(id));
                    if (m.type != Msg.HELLO || m.s.length < 1 || m.i.length < 2) continue;
                    Msg reply = new Msg(humans.size() < capacity ? Msg.WELCOME : Msg.BUSY);
                    reply.to = id;
                    room.send(reply);
                    if (reply.type == Msg.WELCOME && humans.stream().noneMatch(h -> h[3].equals(id))) {
                        String n = m.s[0].length() > 14 ? m.s[0].substring(0, 14) : m.s[0];
                        humans.add(new String[]{n, String.valueOf(m.i[0]), String.valueOf(m.i[1]), id, String.valueOf(m.i.length > 2 ? m.i[2] : -1), m.s.length > 1 ? m.s[1] : ""});
                        changed = true;
                    }
                }
                ticks[0]++;
                room.beacon();
                if (ticks[0] % 5 == 0) {
                    String[] names = new String[humans.size()];
                    for (int i = 0; i < names.length; i++) names[i] = humans.get(i)[0];
                    room.send(new Msg(Msg.LOBBY).s(names));
                }
                if (roomCode.isEmpty() && ticks[0] >= 100) { begin[0].run(); return; }
                if (changed || (roomCode.isEmpty() && ticks[0] % 5 == 0)) redraw.run();
                ui.postDelayed(this, 200);
            }
        });
    }
    private void clientLobby(int my) {
        lobby("Tersambung. Menunggu host memulai...", new ArrayList<>(), null);
        ui.post(new Runnable() {
            int silent;
            public void run() {
                if (my != session) return;
                silent++;
                for (Msg m; (m = room.inbox.poll()) != null; ) {
                    silent = 0;
                    if (m.type == Msg.LOBBY) lobby("Tersambung. Menunggu host memulai...", Arrays.asList(m.s), null);
                    else if (m.type == Msg.START) {
                        try {
                            Game g = new Game(m, room);
                            mode = g.mode;
                            start(g);
                            return;
                        } catch (RuntimeException ignored) { }
                    }
                }
                if (silent > 40) { lobby("Host keluar. Kembali lalu coba lagi.", new ArrayList<>(), null); return; }
                ui.postDelayed(this, 200);
            }
        });
    }

    private void start(Game g) {
        game = g;
        inMenu = false;
        g.sens = prefs.getFloat("sens", 1);
        g.adsSens = prefs.getFloat("ads", 1);
        g.autofire = prefs.getBoolean("autofire", true);
        g.assist = prefs.getBoolean("assist", true) ? prefs.getFloat("assist_power", .7f) : 0;
        g.fx = sfx;
        g.wallSkin = equipped(Data.WALL);
        if (prefs.getBoolean("voice", true)) g.onKill = () -> ui.post(() -> {
            if (voice == null) return;
            String[] lines = {"Terlalu lambat", "Ini wilayahku", "Selamat tinggal", "Cuma segitu?", "Jangan main-main"};
            voice.speak(lines[random.nextInt(lines.length)], android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "kill");
        });
        Renderer3D renderer = new Renderer3D(g);
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setRenderer(renderer);
        int gfx = prefs.getInt("gfx", 2);
        if (gfx < 2) { // gambar 3D di resolusi lebih kecil, tombol HUD tetap tajam
            android.util.DisplayMetrics screen = new android.util.DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(screen);
            float k = gfx == 0 ? .55f : .75f;
            gl.getHolder().setFixedSize((int) (screen.widthPixels * k), (int) (screen.heightPixels * k));
            if (gfx == 0) { renderer.fogStart = 35; renderer.fogSpan = 80; }
        }
        int cross = equipped(Data.CROSS);
        g.cheats = cheats;
        final View[] menu = {null};
        GameLayer frame = new GameLayer(this);
        frame.fourFingers = () -> adminTap(frame, menu, g.host);
        frame.addView(gl);
        Hud hud = new Hud(this, g, renderer, prefs.getBoolean("invert", false), cross, this::askQuit, prefs);
        hud.tutorial = prefs.getInt("games", 0) == 0;
        hud.emotes = myEmotes();
        frame.addView(hud);
        setContentView(frame);
        immersive();
        applyMusicVolume();
        running = true;
        final int my = session;
        new Thread(() -> {
            long last = System.nanoTime();
            while (running && my == session) {
                long now = System.nanoTime();
                g.update(Math.min(.1f, (now - last) / 1e9f));
                last = now;
                if (g.phase == Game.DONE) { ui.post(() -> { if (my == session) result(g); }); return; }
                try { Thread.sleep(16); } catch (InterruptedException e) { return; }
            }
        }).start();
    }
    /** Ketuk 4 jari: buka atau sembunyikan menu admin. */
    private void adminTap(FrameLayout frame, View[] menu, boolean hosting) {
        if (menu[0] != null) { frame.removeView(menu[0]); menu[0] = null; immersive(); return; }
        if (adminUnlocked) { adminMenu(frame, menu, hosting); return; }
        EditText pass = new EditText(this);
        pass.setSingleLine();
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        final int my = session;
        new AlertDialog.Builder(this).setTitle("Password").setView(pass)
                .setPositiveButton("OK", (d, w) -> {
                    if (my != session) return;
                    if (pass.getText().toString().replace(" ", "").equalsIgnoreCase("admin123")) { adminUnlocked = true; adminMenu(frame, menu, hosting); }
                    else Toast.makeText(this, "Salah", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Batal", null).setOnDismissListener(d -> immersive()).show();
    }
    private void adminMenu(FrameLayout frame, View[] menu, boolean hosting) {
        int keep = 0;
        if (menu[0] != null) {
            keep = ((ScrollView) menu[0].findViewWithTag("list")).getScrollY();
            frame.removeView(menu[0]);
        }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(8), dp(10), dp(10));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xf20d1020, 0xf21a1038});
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xff00e5ff);
        panel.setBackground(bg);
        panel.setClickable(true);

        TextView title = new TextView(this);
        title.setText("GODFIRE  VIP MENU   \u00b7   4 jari untuk sembunyikan");
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xff00e5ff);
        title.setPadding(dp(4), 0, 0, dp(4));
        panel.addView(title);
        if (!hosting) {
            TextView warn = new TextView(this);
            warn.setText("Bukan host: cheat yang mengubah darah, damage, dan bot tidak jalan.");
            warn.setTextSize(10);
            warn.setTextColor(0xffffb0a0);
            panel.addView(warn);
        }
        LinearLayout body = new LinearLayout(this);
        panel.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        body.addView(side, new LinearLayout.LayoutParams(dp(96), -1));
        for (int t = 0; t < 3; t++) {
            final int tab = t;
            int count = 0;
            for (int i = 0; i < Cheats.NAMES[t].length; i++) if (cheats.get(t, i)) count++;
            TextView b = pill(Cheats.TABS[t] + (count > 0 ? "  " + count : ""), adminTab == t ? 0xff00b8d4 : 0xff1c2138, adminTab == t ? 0xff06121a : 0xffc8d0e8);
            b.setOnClickListener(v -> { adminTab = tab; ((ScrollView) menu[0].findViewWithTag("list")).scrollTo(0, 0); adminMenu(frame, menu, hosting); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.setMargins(0, dp(3), dp(8), dp(3));
            side.addView(b, lp);
        }

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setTag("list");
        scroll.addView(list);
        body.addView(scroll, new LinearLayout.LayoutParams(0, -1, 1));

        if (adminTab == Cheats.AIM) {
            LinearLayout zones = new LinearLayout(this);
            zones.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = new TextView(this);
            label.setText("AIM Silent kena:");
            label.setTextSize(12);
            label.setTextColor(0xffc8d0e8);
            zones.addView(label, new LinearLayout.LayoutParams(dp(104), -2));
            for (int z = Data.HEAD; z >= Data.LEGS; z--) {
                final int zone = z;
                TextView b = pill(Data.ZONE_NAME[z], cheats.zone == z ? 0xffff2d75 : 0xff1c2138, 0xffffffff);
                b.setOnClickListener(v -> { cheats.zone = zone; adminMenu(frame, menu, hosting); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(32), 1);
                lp.setMargins(dp(2), 0, dp(2), dp(4));
                zones.addView(b, lp);
            }
            list.addView(zones);
        }
        LinearLayout line = null;
        for (int i = 0; i < Cheats.NAMES[adminTab].length; i++) {
            if (i % 2 == 0) { line = new LinearLayout(this); list.addView(line); }
            final int item = i;
            boolean on = cheats.get(adminTab, i);
            TextView b = pill(Cheats.NAMES[adminTab][i] + (on ? "   ON" : ""), on ? 0xff00695c : 0xff171b2e, on ? 0xffffffff : 0xffaab2cc);
            b.setOnClickListener(v -> { cheats.toggle(adminTab, item); adminMenu(frame, menu, hosting); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1);
            lp.setMargins(dp(3), dp(2), dp(3), dp(2));
            line.addView(b, lp);
        }
        if (Cheats.NAMES[adminTab].length % 2 == 1) line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        final int y = keep;
        scroll.post(() -> scroll.scrollTo(0, y));
        menu[0] = panel;
        int w = Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(24));
        frame.addView(panel, new FrameLayout.LayoutParams(w, getResources().getDisplayMetrics().heightPixels - dp(20), Gravity.CENTER));
    }
    private TextView pill(String label, int fill, int color) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(18));
        t.setBackground(d);
        return t;
    }
    private void leave() {
        session++;
        running = false;
        if (room != null) {
            if (!room.host) room.send(new Msg(Msg.LEAVE));
            room.close();
            room = null;
        }
        if (gl != null) { gl.onPause(); gl = null; }
        game = null;
    }
    private void askQuit() {
        new AlertDialog.Builder(this).setMessage("Keluar dari pertandingan?")
                .setPositiveButton("Keluar", (d, w) -> home()).setNegativeButton("Lanjut", null)
                .setOnDismissListener(d -> immersive()).show();
    }

    private void result(Game g) {
        if (g.hostLost) { LinearLayout c = screen(); text(c, "Koneksi ke host terputus, pertandingan dibatalkan.", 18, Color.WHITE); button(c, "LANJUT", true, this::home); return; }
        Msg r = g.result;
        int me = g.self.id, n = g.actors.size();
        int winner = r.i[0], kills = r.i[3 + me * 3], deaths = r.i[4 + me * 3], place = r.i[5 + me * 3];
        boolean tdm = g.mode != Data.BR, duel = g.mode == Data.DUEL, horde = g.mode == Data.ZOMBIE;
        boolean win = tdm ? winner == g.self.team : place == 1;
        boolean draw = tdm && winner < 0;
        int gold = 0, rp;
        if (win) { gold = (duel ? 40 : tdm ? 100 : 150) + kills * 5; rp = (duel ? 12 : tdm ? 25 : 40) + Math.min(10, kills * 2); }
        else if (draw) rp = 0;
        else if (!tdm && place > 0 && place <= 4) rp = 10 + Math.min(10, kills * 2);
        else rp = (duel ? -8 : -15) + Math.min(10, kills);
        if (horde) { gold = r.i[1] * 30 + Math.min(100, kills * 2); rp = 0; } // lawan zombie tidak mengubah rank
        int fetched = equipped(Data.PET) >= 0 ? kills * 2 : 0;
        gold += fetched;
        int times = Events.goldTimes(today(), g.mode);
        gold *= times;
        recordEvents(win, kills, g.headshots);
        String trophy = null;
        if (g.donKilled) { // hadiah skin Legenda dari DON
            Set<String> have = owned();
            List<Integer> pool = new ArrayList<>();
            for (int i = 0; i < Data.SKINS.length; i++) if (Data.SKINS[i].rarity == 3 && !have.contains(String.valueOf(i))) pool.add(i);
            if (pool.isEmpty()) gold += 200;
            else {
                int won = pool.get(random.nextInt(pool.size())), gun = random.nextInt(Data.GUNS);
                while (!Data.isGun(gun)) gun = random.nextInt(Data.GUNS);
                grant(won, gun);
                trophy = Data.SKINS[won].name + (Data.SKINS[won].kind == Data.GUN ? " (" + Data.NAME[gun] + ")" : "");
            }
        }
        int before = prefs.getInt("rp", 0), after = Math.max(0, before + rp);
        prefs.edit().putInt("rp", after).putInt("gold", prefs.getInt("gold", 0) + gold)
                .putInt("games", prefs.getInt("games", 0) + 1).putInt("wins", prefs.getInt("wins", 0) + (win ? 1 : 0)).apply();
        String outcome = win ? "MENANG" : draw ? "SERI" : !tdm && place > 0 ? "#" + place : "KALAH";
        String entry = System.currentTimeMillis() + ";" + Data.MODE_NAME[g.mode] + ";" + outcome + ";" + kills + ";" + deaths + ";" + (after - before);
        List<String> history = new ArrayList<>(Arrays.asList(prefs.getString("history", "").split("\n")));
        history.remove("");
        history.add(0, entry);
        prefs.edit().putString("history", String.join("\n", history.subList(0, Math.min(20, history.size())))).apply();
        List<String> missions = Daily.record(prefs, g.mode, win, g.headshots);
        LinearLayout c = screen();
        for (String done : missions) text(c, "Misi selesai: " + done, 14, 0xff7dffa0);
        if (times > 1 && gold > 0) text(c, "Event: gold x2!", 14, 0xffff8ab0);
        if (fetched > 0) text(c, "Pet memungut +" + fetched + " gold", 13, 0xffffd54a);
        if (g.donKilled) text(c, trophy == null ? "DON kalah: +200 gold" : "DON kalah: dapat " + trophy + "!", 16, 0xffffb000);
        text(c, horde ? (win ? "SEMUA GELOMBANG SELESAI!" : "BERTAHAN " + r.i[1] + " GELOMBANG") : win ? "KAMU MENANG!" : draw ? "SERI" : !tdm && place > 0 ? "Peringkat #" + place : "KALAH", 28, 0xffffb000);
        if (tdm && !horde) text(c, "Skor ronde " + r.i[1 + g.self.team] + " - " + r.i[2 - g.self.team], 16, Color.WHITE);
        text(c, "Kill " + kills + " · Mati " + deaths, 15, Color.WHITE);
        text(c, "+" + gold + " gold · " + (after - before >= 0 ? "+" : "") + (after - before) + " RP · " + Data.rankLabel(after), 15, 0xffffd54a);
        if (!Data.rankName(after).equals(Data.rankName(before)) && after > before) {
            View badge = new View(this);
            badge.setBackground(new Badge(after));
            c.addView(badge, new LinearLayout.LayoutParams(dp(72), dp(72)));
            text(c, "Naik ke " + Data.rankName(after) + "!", 18, 0xffff8a3d);
        }
        List<Actor> table = new ArrayList<>(g.actors);
        table.sort((a, b) -> r.i[3 + b.id * 3] - r.i[3 + a.id * 3]);
        LinearLayout columns = row(c);
        LinearLayout[] side = new LinearLayout[2];
        for (int k = 0; k < 2; k++) {
            side[k] = new LinearLayout(this);
            side[k].setOrientation(LinearLayout.VERTICAL);
            side[k].setPadding(dp(12), 0, dp(12), 0);
            columns.addView(side[k]);
        }
        List<Actor> top = table.subList(0, Math.min(8, n));
        for (int k = 0; k < top.size(); k++) {
            Actor a = top.get(k);
            int col = tdm ? (a.team == g.self.team ? 0 : 1) : k / 4;
            text(side[col], a.name + "   " + r.i[3 + a.id * 3] + " kill / " + r.i[4 + a.id * 3] + " mati", 12,
                    a.id == me ? 0xffffd54a : tdm && a.team == g.self.team ? 0xff6db8ff : 0xffff8a8a);
        }
        button(c, "LANJUT", true, this::home);
        sfx.sound(win ? 2 : 4, 1);
    }

    // ---------- siklus hidup ----------
    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if (focus) immersive(); }
    @Override protected void onPause() { super.onPause(); if (gl != null) gl.onPause(); if (music != null) music.pause(); }
    @Override protected void onResume() { super.onResume(); immersive(); if (gl != null) gl.onResume(); if (music != null) music.start(); }
    @Override public void onBackPressed() {
        if (game != null && game.phase != Game.DONE) askQuit();
        else if (inMenu) super.onBackPressed();
        else home();
    }
    @Override protected void onDestroy() { leave(); if (voice != null) voice.shutdown(); if (sfx != null) sfx.release(); if (music != null) music.release(); super.onDestroy(); }
}
