package com.godfire.game;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Matchmaking dan jalur pesan. Pembuat room = host yang menjalankan pertandingan. */
public final class Room {
    public final String me;
    public boolean host;
    public String base;
    private final Mqtt mqtt;
    public final ConcurrentLinkedQueue<Msg> inbox = new ConcurrentLinkedQueue<>();

    private Room(String me) throws Exception { this.me = me; mqtt = new Mqtt("gf" + me); }

    /** Memblokir beberapa detik; panggil di thread latar. */
    public static Room find(int mode, String code, Msg hello) throws Exception { return find(mode, code, hello, true, true); }
    /** search = cari room yang sudah ada; create = jadi host kalau tidak ada. null kalau tidak ketemu. */
    public static Room find(int mode, String code, Msg hello, boolean search, boolean create) throws Exception {
        Room r = new Room(Long.toHexString(new Random().nextLong()));
        String root = "godfire7/" + mode + "/";
        String wanted = code.isEmpty() ? "+" : "k-" + code;
        LinkedHashSet<String> open = new LinkedHashSet<>();
        r.mqtt.listener = (topic, data) -> {
            Msg m = Msg.read(data);
            if (m != null && m.type == Msg.BEACON) synchronized (open) { open.add(topic.substring(0, topic.lastIndexOf('/'))); }
        };
        if (search) {
            r.mqtt.subscribe(root + wanted + "/open");
            Thread.sleep(2600);
        }
        List<String> found;
        synchronized (open) { found = new ArrayList<>(open); }
        r.mqtt.listener = (topic, data) -> {
            Msg m = Msg.read(data);
            if (m == null || m.from.equals(r.me) || r.base == null || !topic.startsWith(r.base)) return;
            if ((m.to.isEmpty() || m.to.equals(r.me)) && r.inbox.size() < 600) r.inbox.add(m);
        };
        for (String base : found) {
            r.base = base; r.inbox.clear();
            r.mqtt.subscribe(base + "/c");
            Thread.sleep(150);
            r.send(hello);
            for (int t = 0; t < 40; t++) {
                Thread.sleep(100);
                Msg first = r.inbox.peek();
                if (first == null) continue;
                if (first.type == Msg.WELCOME) return r;
                if (first.type == Msg.BUSY) break;
                r.inbox.poll();
            }
        }
        if (!create) { r.close(); return null; }
        r.host = true;
        r.base = root + (code.isEmpty() ? r.me : "k-" + code);
        r.inbox.clear();
        r.mqtt.subscribe(r.base + "/h");
        return r;
    }
    public void send(Msg m) {
        m.from = me;
        mqtt.publish(base + (host ? "/c" : "/h"), m.bytes());
    }
    public void beacon() { Msg m = new Msg(Msg.BEACON); m.from = me; mqtt.publish(base + "/open", m.bytes()); }
    public boolean lost() { return mqtt.isClosed(); }
    public void close() { mqtt.close(); }
}
