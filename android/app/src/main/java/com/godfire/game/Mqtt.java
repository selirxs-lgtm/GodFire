package com.godfire.game;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.*;

/** Klien MQTT kecil (QoS 0). Broker publik dipakai sebagai perantara antar pemain. */
public final class Mqtt {
    public interface Listener { void on(String topic, byte[] data); }
    public static String HOST = System.getProperty("godfire.broker", "broker.hivemq.com");
    public static int PORT = Integer.getInteger("godfire.port", 1883);

    private final Socket socket = new Socket();
    private final LinkedBlockingQueue<byte[]> out = new LinkedBlockingQueue<>(400);
    private volatile boolean closed;
    public volatile Listener listener;

    /** Memblokir; panggil di thread latar. */
    public Mqtt(String clientId) throws IOException {
        socket.connect(new InetSocketAddress(HOST, PORT), 7000);
        socket.setTcpNoDelay(true);
        socket.setSoTimeout(8000);
        OutputStream os = socket.getOutputStream();
        DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(b);
        d.writeUTF("MQTT"); d.writeByte(4); d.writeByte(2); d.writeShort(30); d.writeUTF(clientId);
        os.write(packet(0x10, b.toByteArray())); os.flush();
        if ((in.readUnsignedByte() & 0xf0) != 0x20) throw new IOException("server menolak");
        byte[] ack = new byte[readLength(in)]; in.readFully(ack);
        if (ack.length < 2 || ack[1] != 0) throw new IOException("server menolak");
        socket.setSoTimeout(0);
        Thread writer = new Thread(() -> {
            long lastPing = System.currentTimeMillis();
            try {
                while (!closed) {
                    byte[] p = out.poll(1, TimeUnit.SECONDS);
                    if (p != null) os.write(p);
                    if (System.currentTimeMillis() - lastPing > 10000) { os.write(new byte[]{(byte) 0xC0, 0}); lastPing = System.currentTimeMillis(); }
                    os.flush();
                }
            } catch (Exception e) { close(); }
        });
        Thread reader = new Thread(() -> {
            try {
                while (!closed) {
                    int head = in.readUnsignedByte(), len = readLength(in);
                    if (len > 65536) throw new IOException("paket terlalu besar");
                    byte[] body = new byte[len]; in.readFully(body);
                    if ((head & 0xf0) == 0x30) {
                        DataInputStream p = new DataInputStream(new ByteArrayInputStream(body));
                        String topic = p.readUTF();
                        byte[] data = new byte[p.available()]; p.readFully(data);
                        Listener l = listener;
                        if (l != null) l.on(topic, data);
                    }
                }
            } catch (Exception e) { close(); }
        });
        writer.setDaemon(true); reader.setDaemon(true);
        writer.start(); reader.start();
    }
    public boolean isClosed() { return closed; }
    private static int readLength(DataInputStream in) throws IOException {
        int len = 0, shift = 0, b;
        do { b = in.readUnsignedByte(); len |= (b & 127) << shift; shift += 7; } while ((b & 128) != 0 && shift < 28);
        return len;
    }
    private static byte[] packet(int head, byte[] body) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(head);
        int n = body.length;
        do { int x = n & 127; n >>= 7; b.write(n > 0 ? x | 128 : x); } while (n > 0);
        b.write(body, 0, body.length);
        return b.toByteArray();
    }
    public void subscribe(String topic) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(b);
            d.writeShort(1); d.writeUTF(topic); d.writeByte(0);
            out.offer(packet(0x82, b.toByteArray()));
        } catch (IOException ignored) { }
    }
    public void publish(String topic, byte[] data) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(b);
            d.writeUTF(topic); d.write(data);
            out.offer(packet(0x30, b.toByteArray()));
        } catch (IOException ignored) { }
    }
    public void close() {
        if (closed) return;
        closed = true;
        // beri waktu pesan terakhir terkirim
        new Thread(() -> {
            try { Thread.sleep(300); socket.close(); } catch (Exception ignored) { }
        }).start();
    }
}
