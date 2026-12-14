package com.ko6gvh.aprs2tak;

import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A tiny TAK server that only listens inside the phone (127.0.0.1:18087, plain TCP).
 *
 * ATAK stops listening on its UDP inputs (4242) whenever the phone has no network, but a
 * TAK server connection to 127.0.0.1 keeps working with Wi-Fi and data off. In ATAK, add a
 * server: address 127.0.0.1, Advanced options, protocol TCP, port 18087.
 *
 * Every CoT event APRS2TAK makes is streamed to each connected ATAK. When ATAK connects (or
 * reconnects) it gets every marker that isn't stale yet, so the map fills right away.
 * ATAK's keep-alive pings (t-x-c-t) are answered so it doesn't drop the link.
 *
 * Each ATAK connection has its own small outgoing queue and writer thread, so a connection that
 * stops reading can never hold up APRS2TAK's sending (or the other connections). A connection
 * that hasn't accepted anything for a minute is closed; ATAK reconnects on its own.
 *
 * Every start() gets a new generation number; threads from an older start stop on their own,
 * so turning the bridge off and on quickly never leaves extra threads behind.
 */
final class LocalTak {

    private static final String TAG = "APRS2TAK";
    static final String HOST = "127.0.0.1";
    static final int PORT = 18087;
    private static final int MAX_KEEP = 300;          // markers kept for replay
    private static final int QUEUE = 400;             // events waiting per connection
    private static final long KEEPALIVE_MS = 20_000;
    private static final long STUCK_MS = 60_000;      // a connection that takes nothing for this long is closed

    private static final Object LOCK = new Object();
    private static final List<Client> CLIENTS = new ArrayList<>();
    /** uid -> latest event, for replay when ATAK connects. Oldest first. */
    private static final LinkedHashMap<String, Kept> KEPT = new LinkedHashMap<>();

    private static ServerSocket server;
    private static int generation = 0;                // bumped by every start() and stop()
    private static boolean running;                   // between start() and stop()
    static volatile String error = null;              // why the server couldn't start, if it didn't
    static volatile long lastConnect = 0;

    private static final Pattern UID = Pattern.compile("<event[^>]*?\\suid=\"([^\"]*)\"");
    private static final Pattern STALE = Pattern.compile("<event[^>]*?\\sstale=\"([^\"]*)\"");

    private static final class Kept {
        final String xml;
        final long stale;

        Kept(String xml, long stale) {
            this.xml = xml;
            this.stale = stale;
        }
    }

    private LocalTak() {
    }

    // ================================================================ lifecycle

    /** Opens the server in the background (Android doesn't allow network calls on the main thread). */
    static void start() {
        final int gen;
        synchronized (LOCK) {
            if (running) return;
            running = true;
            gen = ++generation;
            error = null;
        }
        Thread t = new Thread(() -> run(gen), "aprs2tak-tak-" + gen);
        t.setDaemon(true);
        t.start();
    }

    static void stop() {
        List<Client> old;
        synchronized (LOCK) {
            running = false;
            generation++;                       // every thread from the old start sees this and ends
            closeQuietly(server);
            server = null;
            old = new ArrayList<>(CLIENTS);
            CLIENTS.clear();
        }
        for (Client c : old) c.close();
        Log.d(TAG, "Local TAK server stopped");
    }

    static boolean listening() {
        synchronized (LOCK) {
            return server != null && !server.isClosed();
        }
    }

    static int clients() {
        synchronized (LOCK) {
            return CLIENTS.size();
        }
    }

    private static boolean current(int gen) {
        synchronized (LOCK) {
            return gen == generation;
        }
    }

    // ================================================================ sending

    /**
     * Queues one event for every connected ATAK and keeps it for replay. Never blocks on a socket.
     * Returns how many connections it was queued for.
     */
    static int publish(String xml) {
        String body = stripDeclaration(xml);
        keep(body);
        List<Client> now;
        synchronized (LOCK) {
            now = new ArrayList<>(CLIENTS);
        }
        int sent = 0;
        for (Client c : now) if (c.offer(body)) sent++;
        return sent;
    }

    private static void keep(String body) {
        Matcher u = UID.matcher(body);
        if (!u.find()) return;
        String uid = u.group(1);
        Matcher s = STALE.matcher(body);
        long stale = s.find() ? parseTime(s.group(1)) : 0;
        if (stale <= 0) stale = System.currentTimeMillis() + 30 * 60_000L;
        synchronized (KEPT) {
            KEPT.remove(uid);                       // re-insert so it moves to the newest end
            KEPT.put(uid, new Kept(body, stale));
            while (KEPT.size() > MAX_KEEP) {
                Iterator<String> it = KEPT.keySet().iterator();
                it.next();
                it.remove();
            }
        }
    }

    private static List<String> replay() {
        long now = System.currentTimeMillis();
        List<String> out = new ArrayList<>();
        synchronized (KEPT) {
            Iterator<Map.Entry<String, Kept>> it = KEPT.entrySet().iterator();
            while (it.hasNext()) {
                Kept k = it.next().getValue();
                if (k.stale <= now) it.remove();
                else out.add(k.xml);
            }
        }
        return out;
    }

    // ================================================================ server threads

    /** One start(): open the port, then accept connections until stop() or a newer start(). */
    private static void run(int gen) {
        ServerSocket s = null;
        IOException failure = null;
        // a quick bridge off/on can leave the previous server holding the port for a moment: retry briefly
        for (int attempt = 0; attempt < 8 && s == null && current(gen); attempt++) {
            if (attempt > 0) sleep(250);
            try {
                ServerSocket t = new ServerSocket();
                t.setReuseAddress(true);
                try {
                    t.bind(new InetSocketAddress(InetAddress.getByName(HOST), PORT));
                    s = t;
                } catch (IOException e) {
                    closeQuietly(t);
                    throw e;
                }
            } catch (IOException e) {
                failure = e;
            }
        }
        if (s == null) {
            IOException e = failure != null ? failure : new IOException("stopped");
            if (current(gen)) {
                error = e.getMessage() == null ? "could not open port " + PORT : e.getMessage();
                synchronized (LOCK) {
                    if (gen == generation) running = false;     // let a later start() try again
                }
            }
            Log.e(TAG, "Local TAK server didn't start", e);
            return;
        }
        synchronized (LOCK) {
            if (gen != generation) {                // stopped while we were opening
                closeQuietly(s);
                return;
            }
            server = s;
        }
        Log.d(TAG, "Local TAK server listening on " + HOST + ":" + PORT);

        Thread k = new Thread(() -> keepAliveLoop(gen), "aprs2tak-tak-keepalive-" + gen);
        k.setDaemon(true);
        k.start();

        while (current(gen)) {
            try {
                Socket sock = s.accept();
                sock.setTcpNoDelay(true);
                Client c = new Client(sock);
                synchronized (LOCK) {
                    if (gen != generation) {        // stopped while accepting
                        c.close();
                        return;
                    }
                    CLIENTS.add(c);
                }
                lastConnect = System.currentTimeMillis();
                Log.d(TAG, "ATAK connected to the local TAK server");
                for (String xml : replay()) c.offer(xml);
                c.start();
            } catch (IOException e) {
                if (!current(gen) || s.isClosed()) return;      // closed by stop()
                Log.e(TAG, "Local TAK accept failed", e);
                sleep(500);
            }
        }
    }

    /** Pings every connection now and then, and closes any connection that has stopped reading. */
    private static void keepAliveLoop(int gen) {
        while (current(gen)) {
            if (!sleep(KEEPALIVE_MS)) return;
            List<Client> now;
            synchronized (LOCK) {
                if (gen != generation) return;
                now = new ArrayList<>(CLIENTS);
            }
            long t = System.currentTimeMillis();
            for (Client c : now) {
                if (c.stuckSince(t) > STUCK_MS) {
                    Log.d(TAG, "ATAK connection stopped reading; closing it");
                    drop(c);
                } else {
                    c.offer(pong());
                }
            }
        }
    }

    private static void drop(Client c) {
        boolean removed;
        synchronized (LOCK) {
            removed = CLIENTS.remove(c);
        }
        c.close();
        if (removed) Log.d(TAG, "ATAK disconnected from the local TAK server");
    }

    // ================================================================ one ATAK connection

    private static final class Client {
        private final Socket sock;
        private final OutputStream out;
        private final InputStream in;
        private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(QUEUE);
        private volatile boolean closed = false;
        /** When the oldest waiting event was queued (0 = nothing waiting); used to spot a stuck reader. */
        private volatile long waitingSince = 0;

        Client(Socket sock) throws IOException {
            this.sock = sock;
            this.out = sock.getOutputStream();
            this.in = sock.getInputStream();
        }

        void start() {
            Thread r = new Thread(this::readLoop, "aprs2tak-tak-read");
            r.setDaemon(true);
            r.start();
            Thread w = new Thread(this::writeLoop, "aprs2tak-tak-write");
            w.setDaemon(true);
            w.start();
        }

        /** Queues an event. If the queue is full, the oldest waiting event is dropped. */
        boolean offer(String xml) {
            if (closed) return false;
            synchronized (queue) {
                if (waitingSince == 0) waitingSince = System.currentTimeMillis();
                while (!queue.offer(xml)) queue.poll();
            }
            return true;
        }

        long stuckSince(long now) {
            long w = waitingSince;
            return w == 0 ? 0 : now - w;
        }

        private void writeLoop() {
            try {
                while (!closed) {
                    String xml = queue.poll(1, TimeUnit.SECONDS);
                    if (xml == null) continue;
                    out.write(xml.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    synchronized (queue) {
                        waitingSince = queue.isEmpty() ? 0 : System.currentTimeMillis();
                    }
                }
            } catch (IOException | InterruptedException ignored) {
            }
            drop(this);
        }

        /** ATAK sends its own position and pings; we only need to answer the pings. */
        private void readLoop() {
            byte[] buf = new byte[4096];
            StringBuilder pending = new StringBuilder();
            final String ping = "\"t-x-c-t\"";
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    pending.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                    int i;
                    while ((i = pending.indexOf(ping)) >= 0) {   // works for <event .../> too
                        offer(pong());
                        pending.delete(0, i + ping.length());
                    }
                    // keep only a short tail, in case a ping is split between two reads
                    if (pending.length() > 64) pending.delete(0, pending.length() - 64);
                }
            } catch (IOException ignored) {
            }
            drop(this);
        }

        void close() {
            closed = true;
            queue.clear();
            try {
                sock.close();                  // also unblocks a write that's stuck
            } catch (IOException ignored) {
            }
        }
    }

    // ================================================================ helpers

    private static String pong() {
        long now = System.currentTimeMillis();
        String t = Cot.cotTime(now);
        return "<event version=\"2.0\" uid=\"takPong\" type=\"t-x-c-t-r\" how=\"h-g-i-g-o\""
                + " time=\"" + t + "\" start=\"" + t + "\" stale=\"" + Cot.cotTime(now + 20_000) + "\">"
                + "<point lat=\"0.0\" lon=\"0.0\" hae=\"0.0\" ce=\"9999999.0\" le=\"9999999.0\"/>"
                + "<detail/></event>";
    }

    private static String stripDeclaration(String xml) {
        String s = xml.trim();
        if (s.startsWith("<?xml")) {
            int e = s.indexOf("?>");
            if (e >= 0) s = s.substring(e + 2).trim();
        }
        return s;
    }

    private static long parseTime(String s) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            java.util.Date d = f.parse(s);
            return d == null ? 0 : d.getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    private static boolean sleep(long ms) {
        try {
            Thread.sleep(ms);
            return true;
        } catch (InterruptedException e) {
            return false;
        }
    }

    private static void closeQuietly(ServerSocket s) {
        if (s == null) return;
        try {
            s.close();
        } catch (IOException ignored) {
        }
    }
}
