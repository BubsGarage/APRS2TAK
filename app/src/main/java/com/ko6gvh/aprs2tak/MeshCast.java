package com.ko6gvh.aprs2tak;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.util.Log;

import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optional "Share on mesh": also sends each station's CoT as UDP multicast, by default to ATAK's
 * SA multicast group 239.2.3.1:6969. Every ATAK on the same network (an OpenMANET / batman-adv
 * mesh, for example) then sees the APRS stations too, with no TAK server.
 *
 * - Off by default (BRIDGE 4). Address, port and TTL are set in BRIDGE 5.
 * - Sends on Wi-Fi (or Ethernet), never on mobile data.
 * - TTL 1 by default: one network hop. A batman-adv mesh is one layer-2 network, so that reaches
 *   every node; routed meshes may need more.
 * - At most one update per station every 30 s, unless it moved, so a busy APRS area can't
 *   flood a slow link. The test marker always goes out.
 * - Our own copy isn't looped back (this phone's ATAK already has it from the local server).
 */
final class MeshCast {

    private static final String TAG = "APRS2TAK";
    static final String DEFAULT_ADDR = "239.2.3.1:6969";
    static final int DEFAULT_TTL = 1;
    static final String KEY_ON = "meshOn", KEY_ADDR = "meshAddr", KEY_TTL = "meshTtl";
    static final String PERM_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final long MIN_GAP_MS = 30_000;
    private static final double MOVED_M = 50;
    private static final long IFACE_CACHE_MS = 10_000;

    private static final Pattern ADDR = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3}):(\\d{1,5})$");

    // status for the app's screens
    static volatile int sent = 0;
    static volatile long lastSent = 0;
    static volatile String lastIface = null;
    static volatile String error = null;

    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor();
    private static final Map<String, double[]> LAST = new HashMap<>();   // uid -> {time, lat, lon}
    private static MulticastSocket socket;
    private static String socketIface;
    private static int socketTtl = -1;
    private static String cachedIface;
    private static long cachedAt = 0;

    private MeshCast() {
    }

    // ================================================================ settings

    static boolean enabled(Context c) {
        return prefs(c).getBoolean(KEY_ON, false);
    }

    static String address(Context c) {
        String a = prefs(c).getString(KEY_ADDR, DEFAULT_ADDR);
        return validAddress(a) ? a : DEFAULT_ADDR;
    }

    static int ttl(Context c) {
        int t = prefs(c).getInt(KEY_TTL, DEFAULT_TTL);
        return t >= 1 && t <= 32 ? t : DEFAULT_TTL;
    }

    /** "239.2.3.1:6969": a multicast address (224.0.0.0 to 239.255.255.255) and a port. */
    static boolean validAddress(String a) {
        if (a == null) return false;
        Matcher m = ADDR.matcher(a.trim());
        if (!m.matches()) return false;
        for (int i = 1; i <= 4; i++) if (Integer.parseInt(m.group(i)) > 255) return false;
        int first = Integer.parseInt(m.group(1));
        int port = Integer.parseInt(m.group(5));
        return first >= 224 && first <= 239 && port >= 1 && port <= 65535;
    }

    /** Android 17 asks the user before an app may use the local network (multicast included). */
    static boolean permissionOk(Context c) {
        return Build.VERSION.SDK_INT < 37
                || c.checkSelfPermission(PERM_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
    }

    // ================================================================ sending

    /**
     * Shares one CoT event on the mesh, if sharing is on. force skips the per-station limit
     * (the test marker). Returns false if it wasn't sent (off, too soon, no Wi-Fi, no permission).
     */
    static boolean send(Context ctx, String uid, String xml, double lat, double lon, boolean force) {
        final Context c = ctx.getApplicationContext();
        if (!enabled(c)) return false;
        if (!force && !due(uid, lat, lon)) return false;
        if (!permissionOk(c)) {
            error = "needs the Nearby devices permission";
            return false;
        }
        final String addr = address(c);
        final int ttl = ttl(c);
        final byte[] data = xml.getBytes(StandardCharsets.UTF_8);
        SENDER.execute(() -> {
            String iface = findInterface(c);
            lastIface = iface;
            if (iface == null) {
                error = "no Wi-Fi";
                return;
            }
            try {
                int colon = addr.lastIndexOf(':');
                InetAddress group = InetAddress.getByName(addr.substring(0, colon));
                int port = Integer.parseInt(addr.substring(colon + 1));
                MulticastSocket s = socketFor(iface, ttl);
                s.send(new DatagramPacket(data, data.length, group, port));
                sent++;
                lastSent = System.currentTimeMillis();
                error = null;
            } catch (Exception e) {
                error = e.getMessage() == null ? "send failed" : e.getMessage();
                closeSocket();
                Log.e(TAG, "Mesh multicast failed", e);
            }
        });
        return true;
    }

    /** Per-station limit: once every 30 s, or sooner if it moved more than 50 m. */
    private static boolean due(String uid, double lat, double lon) {
        long now = System.currentTimeMillis();
        synchronized (LAST) {
            double[] l = LAST.get(uid);
            boolean go = l == null || now - (long) l[0] >= MIN_GAP_MS || metres(l[1], l[2], lat, lon) > MOVED_M;
            if (go) LAST.put(uid, new double[]{now, lat, lon});
            if (LAST.size() > 600) {                    // forget stations not heard for an hour
                Iterator<double[]> it = LAST.values().iterator();
                while (it.hasNext()) if (now - (long) it.next()[0] > 3_600_000L) it.remove();
            }
            return go;
        }
    }

    private static double metres(double lat1, double lon1, double lat2, double lon2) {
        double dy = (lat2 - lat1) * 111_320.0;
        double dx = (lon2 - lon1) * 111_320.0 * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static MulticastSocket socketFor(String iface, int ttl) throws Exception {
        if (socket != null && iface.equals(socketIface) && ttl == socketTtl) return socket;
        closeSocket();
        MulticastSocket s = new MulticastSocket();
        s.setTimeToLive(ttl);
        //noinspection deprecation
        s.setLoopbackMode(true);       // true = DON'T loop back; this phone's ATAK already has it
        NetworkInterface ni = NetworkInterface.getByName(iface);
        if (ni != null) s.setNetworkInterface(ni);
        socket = s;
        socketIface = iface;
        socketTtl = ttl;
        return s;
    }

    private static void closeSocket() {
        if (socket != null) socket.close();
        socket = null;
        socketIface = null;
        socketTtl = -1;
    }

    // ================================================================ which network

    /**
     * The Wi-Fi (or Ethernet) interface to send on, e.g. "wlan0"; null if there isn't one.
     * Mobile data is never used. Falls back to the phone's own hotspot interface.
     */
    static String findInterface(Context ctx) {
        long now = System.currentTimeMillis();
        synchronized (MeshCast.class) {
            if (now - cachedAt < IFACE_CACHE_MS) return cachedIface;
        }
        String found = null;
        try {
            ConnectivityManager cm = ctx.getApplicationContext().getSystemService(ConnectivityManager.class);
            String wifi = null, eth = null;
            if (cm != null) {
                //noinspection deprecation
                for (Network n : cm.getAllNetworks()) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    LinkProperties lp = cm.getLinkProperties(n);
                    if (nc == null || lp == null || lp.getInterfaceName() == null) continue;
                    if (wifi == null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = lp.getInterfaceName();
                    else if (eth == null && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) eth = lp.getInterfaceName();
                }
            }
            found = wifi != null ? wifi : eth;
            if (found == null) found = hotspotInterface();
        } catch (Exception e) {
            Log.e(TAG, "Couldn't look up the Wi-Fi network", e);
        }
        synchronized (MeshCast.class) {
            cachedIface = found;
            cachedAt = now;
        }
        return found;
    }

    /** This phone's own hotspot (not listed as a network): an up, IPv4, Wi-Fi-named interface. */
    private static String hotspotInterface() throws Exception {
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            String name = ni.getName();
            if (!ni.isUp() || ni.isLoopback() || !ni.supportsMulticast()) continue;
            if (!(name.startsWith("wlan") || name.startsWith("swlan") || name.startsWith("ap"))) continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (a instanceof Inet4Address) return name;
            }
        }
        return null;
    }
}
