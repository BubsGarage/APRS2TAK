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
 */
final class LocalTak {

    private static final String TAG = "APRS2TAK";
    static final String HOST = "127.0.0.1";
    static final int PORT = 18087;
    private static final int MAX_KEEP = 300;
    private static final long KEEPALIVE_MS = 20_000;

    private static final Object LOCK = new Object();
    private static final List<Client> CLIENTS = new ArrayList<>();
    /** uid -> latest event, for replay when ATAK connects. Oldest first. */
    private static final LinkedHashMap<String, Kept> KEPT = new LinkedHashMap<>();

    private static ServerSocket server;
    private static boolean starting;
    private static boolean wanted;          // false once stop() is called
    private static volatile Thread acceptThread, keepAliveThread;
    static volatile String error = null;          // why the server couldn't start, if it didn't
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
        synchronized (LOCK) {
            wanted = true;
            if (server != null || starting) return;
            starting = true;
        }
        Thread t = new Thread(() -> {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(InetAddress.getByName(HOST), PORT));
                synchronized (LOCK) {
                    if (!wanted) {              // the bridge was stopped while we were opening
                        s.close();
                        return;
                    }
                    server = s;
                    error = null;
                }
            } catch (IOException e) {
                error = e.getMessage() == null ? "could not open port " + PORT : e.getMessage();
                Log.e(TAG, "Local TAK server didn't start", e);
                return;
            } finally {
                synchronized (LOCK) {
                    starting = false;
                }
            }
            keepAliveThread = new Thread(LocalTak::keepAliveLoop, "aprs2tak-tak-keepalive");
            keepAliveThread.setDaemon(true);
            keepAliveThread.start();
            Log.d(TAG, "Local TAK server listening on " + HOST + ":" + PORT);
            acceptLoop();
        }, "aprs2tak-tak-accept");
        t.setDaemon(true);
        acceptThread = t;
        t.start();
    }

    static void stop() {
        List<Client> old;
        synchronized (LOCK) {
            wanted = false;
            if (server != null) {
                try {
                    server.close();
                } catch (IOException ignored) {
                }
            }
            server = null;
            old = new ArrayList<>(CLIENTS);
            CLIENTS.clear();
        }
        for (Client c : old) c.close();
        Thread k = keepAliveThread;
        if (k != null) k.interrupt();
        acceptThread = null;
        keepAliveThread = null;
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

    // ================================================================ sending

    /** Streams one event to every connected ATAK and keeps it for replay. Returns clients reached. */
    static int publish(String xml) {
        String body = stripDeclaration(xml);
        keep(body);
        List<Client> now;
        synchronized (LOCK) {
            now = new ArrayList<>(CLIENTS);
        }
        int sent = 0;
        for (Client c : now) if (c.write(body)) sent++;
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

    // ================================================================ threads

    private static void acceptLoop() {
        while (true) {
            ServerSocket s;
            synchronized (LOCK) {
                s = server;
            }
            if (s == null || s.isClosed()) return;
            try {
                Socket sock = s.accept();
                sock.setTcpNoDelay(true);
                Client c = new Client(sock);
                synchronized (LOCK) {
                    CLIENTS.add(c);
                }
                lastConnect = System.currentTimeMillis();
                Log.d(TAG, "ATAK connected to the local TAK server");
                c.startReading();
                for (String xml : replay()) c.write(xml);
            } catch (IOException e) {
                if (!listening()) return;          // closed by stop()
                Log.e(TAG, "Local TAK accept failed", e);
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    private static void keepAliveLoop() {
        while (listening()) {
            try {
                Thread.sleep(KEEPALIVE_MS);
            } catch (InterruptedException e) {
                return;
            }
            List<Client> now;
            synchronized (LOCK) {
                now = new ArrayList<>(CLIENTS);
            }
            for (Client c : now) c.write(pong());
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

        Client(Socket sock) throws IOException {
            this.sock = sock;
            this.out = sock.getOutputStream();
            this.in = sock.getInputStream();
        }

        void startReading() {
            Thread t = new Thread(this::readLoop, "aprs2tak-tak-client");
            t.setDaemon(true);
            t.start();
        }

        /** ATAK sends its own position and pings; we only need to answer the pings. */
        private void readLoop() {
            byte[] buf = new byte[4096];
            StringBuilder pending = new StringBuilder();
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    pending.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                    int end;
                    while ((end = pending.indexOf("</event>")) >= 0) {
                        String ev = pending.substring(0, end);
                        pending.delete(0, end + 8);
                        if (ev.contains("type=\"t-x-c-t\"")) write(pong());
                    }
                    // an event with no </event> (self-closing, or junk): don't let it grow forever
                    if (pending.length() > 65536) pending.setLength(0);
                }
            } catch (IOException ignored) {
            }
            drop(this);
        }

        synchronized boolean write(String xml) {
            try {
                out.write(xml.getBytes(StandardCharsets.UTF_8));
                out.flush();
                return true;
            } catch (IOException e) {
                new Thread(() -> drop(this)).start();
                return false;
            }
        }

        void close() {
            try {
                sock.close();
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
}
