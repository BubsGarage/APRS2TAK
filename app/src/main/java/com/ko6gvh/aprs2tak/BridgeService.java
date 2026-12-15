package com.ko6gvh.aprs2tak;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Listens for APRS position broadcasts from APRSdroid (https://aprsdroid.org/api/)
 * and from PocketPacket (same extras, its own action names), and sends each
 * received APRS position to ATAK as a CoT message on 127.0.0.1:4242/udp
 * (ATAK's "Default" input). Everything stays on the phone.
 */
public class BridgeService extends Service {

    private static final String TAG = "APRS2TAK";
    private static final String PREFIX = "org.aprsdroid.app.";
    private static final String ACTION_POSITION = PREFIX + "POSITION";
    private static final String ACTION_STARTED = PREFIX + "SERVICE_STARTED";
    // PocketPacket (Hamer Radio Labs): the phone is the TNC, no APRSdroid needed
    private static final String PP_PREFIX = "com.bubsgarage.pocketpacket.";
    private static final String PP_POSITION = PP_PREFIX + "POSITION";
    private static final String PP_STARTED = PP_PREFIX + "SERVICE_STARTED";

    static final String SRC_APRSDROID = "aprsdroid", SRC_POCKETPACKET = "pocketpacket", SRC_BOTH = "both";
    private static final String CHANNEL_ID = "bridge";
    private static final int MAX_RECENT = 200;
    private static final int MAX_CALL = 16;       // APRS callsigns and object names are 9 or fewer
    private static final int MAX_PACKET = 512;    // a whole APRS packet is far shorter

    static boolean validPosition(double lat, double lon) {
        return !Double.isNaN(lat) && !Double.isNaN(lon) && !Double.isInfinite(lat) && !Double.isInfinite(lon)
                && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180 && !(lat == 0 && lon == 0);
    }

    /** One station heard by APRSdroid. */
    static final class Station {
        String call;
        String source;
        String via;       // APRSdroid or PocketPacket
        String symbol;
        String packet;
        double lat, lon;
        long first, last;
        int count;
        boolean hidden;   // own beacon, not sent to ATAK

        /** The UI gets copies, so it never sees a station half-way through an update. */
        Station copy() {
            Station s = new Station();
            s.call = call;
            s.source = source;
            s.via = via;
            s.symbol = symbol;
            s.packet = packet;
            s.lat = lat;
            s.lon = lon;
            s.first = first;
            s.last = last;
            s.count = count;
            s.hidden = hidden;
            return s;
        }
    }

    // status shown in the app
    static volatile boolean running = false;
    static volatile int forwarded = 0;
    static volatile String lastCall = "";
    static volatile long lastTime = 0;
    static volatile long lastHeard = 0;          // any packet from either app, sent or hidden
    static volatile long lastHeardAprsdroid = 0;
    static volatile long lastHeardPocket = 0;
    static volatile Location ownLocation;         // our own beacon position (for the test marker)
    private static final List<Station> RECENT = new ArrayList<>();

    private String typedCall = "";      // callsign typed in the app
    private String aprsdroidCall = "";  // callsign APRSdroid reports when it starts
    private String pocketCall = "";     // callsign PocketPacket reports when it starts

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_STARTED.equals(action)) {
                String c = intent.getStringExtra("callsign");
                if (c != null) aprsdroidCall = c.trim();
            } else if (PP_STARTED.equals(action)) {
                String c = intent.getStringExtra("callsign");
                if (c != null) pocketCall = c.trim();
            } else if (ACTION_POSITION.equals(action) || PP_POSITION.equals(action)) {
                boolean pocket = PP_POSITION.equals(action);
                if (!listensTo(context, pocket)) return;      // the other app, and Source says no
                try {
                    handlePosition(intent, pocket ? "PocketPacket" : "APRSdroid");
                } catch (Exception e) {
                    Log.e(TAG, "Could not forward position", e);
                }
            }
        }
    };

    static String source(Context c) {
        String s = c.getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                .getString(MainActivity.KEY_SOURCE, SRC_BOTH);
        return SRC_APRSDROID.equals(s) || SRC_POCKETPACKET.equals(s) ? s : SRC_BOTH;
    }

    private static boolean listensTo(Context c, boolean pocket) {
        String s = source(c);
        return SRC_BOTH.equals(s) || (pocket ? SRC_POCKETPACKET : SRC_APRSDROID).equals(s);
    }

    /** Newest first, copies. */
    static List<Station> recent() {
        synchronized (RECENT) {
            List<Station> out = new ArrayList<>(RECENT.size());
            for (Station s : RECENT) out.add(s.copy());
            return out;
        }
    }

    static int stationCount() {
        synchronized (RECENT) {
            int n = 0;
            for (Station s : RECENT) if (!s.hidden) n++;
            return n;
        }
    }

    static Station newestWithPosition() {
        synchronized (RECENT) {
            return RECENT.isEmpty() ? null : RECENT.get(0).copy();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startAsForeground();
        loadCallsign();

        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_POSITION);
        filter.addAction(ACTION_STARTED);
        filter.addAction(PP_POSITION);
        filter.addAction(PP_STARTED);
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED);

        LocalTak.start();
        running = true;
        Log.d(TAG, "Bridge started, sending to " + Cot.ATAK_HOST + ":" + Cot.ATAK_PORT
                + " and the local TAK server " + LocalTak.HOST + ":" + LocalTak.PORT);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        loadCallsign();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        LocalTak.stop();
        try {
            unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
        }
        Log.d(TAG, "Bridge stopped");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void loadCallsign() {
        typedCall = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                .getString(MainActivity.KEY_CALL, "").trim();
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, "APRS bridge", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("APRS2TAK running")
                .setContentText("Sending APRS stations to ATAK")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        int type = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
        ServiceCompat.startForeground(this, 1, n, type);
    }

    @SuppressWarnings("deprecation")
    private void handlePosition(Intent intent, String via) {
        String source = intent.getStringExtra("source");
        String callsign = intent.getStringExtra("callsign");
        String packet = intent.getStringExtra("packet");
        Location loc = intent.getParcelableExtra("location");
        if (callsign == null || loc == null) return;
        // Any app on the phone can send these broadcasts, so only take values that make sense.
        callsign = Cot.clean(callsign).trim();
        if (callsign.isEmpty() || callsign.length() > MAX_CALL) return;
        if (!validPosition(loc.getLatitude(), loc.getLongitude())) return;
        if (source != null) {
            source = Cot.clean(source).trim();
            if (source.isEmpty() || source.length() > MAX_CALL) source = null;
        }
        if (packet != null && packet.length() > MAX_PACKET) packet = packet.substring(0, MAX_PACKET);
        lastHeard = System.currentTimeMillis();
        if (via.equals("PocketPacket")) lastHeardPocket = lastHeard;
        else lastHeardAprsdroid = lastHeard;

        // read settings each time so changes in the app apply right away
        loadCallsign();
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        int staleMinutes = prefs.getInt(MainActivity.KEY_STALE, MainActivity.DEFAULT_STALE);

        char[] sym = Cot.parseSymbol(packet);
        boolean own = source != null && callsign.equalsIgnoreCase(source) && isOwnCall(source);
        if (own) ownLocation = loc;
        record(callsign, source, via, packet, sym, loc, own);

        // Skip our own beacons (ATAK already shows us). Objects we send still show.
        if (own) return;

        StringBuilder remarks = new StringBuilder("APRS via ").append(via);
        if (sym != null) remarks.append(" [symbol ").append(Cot.symbolText(sym)).append("]");
        if (source != null && !source.equalsIgnoreCase(callsign)) {
            remarks.append(" (object from ").append(source).append(")");
        }
        if (packet != null) remarks.append("\n").append(packet);

        String uid = "APRS." + callsign.replaceAll("\\s+", "_");
        String xml = Cot.build(uid, callsign, remarks.toString(), loc, sym, staleMinutes);
        MeshCast.send(this, uid, xml, loc.getLatitude(), loc.getLongitude(), false);   // if "Share on mesh" is on
        final String call = callsign;
        Cot.send(xml, ok -> {
            if (!ok) return;
            forwarded++;
            lastCall = call;
            lastTime = System.currentTimeMillis();
            Log.d(TAG, "Sent " + call);
        });
    }

    private Station record(String call, String source, String via, String packet, char[] sym, Location loc,
                           boolean hidden) {
        long now = System.currentTimeMillis();
        synchronized (RECENT) {
            Station st = null;
            for (int i = 0; i < RECENT.size(); i++) {
                if (RECENT.get(i).call.equalsIgnoreCase(call)) {
                    st = RECENT.remove(i);
                    break;
                }
            }
            if (st == null) {
                st = new Station();
                st.call = call;
                st.first = now;
            }
            st.source = source;
            st.via = via;
            st.packet = Cot.clean(packet);
            st.symbol = Cot.symbolText(sym);
            st.lat = loc.getLatitude();
            st.lon = loc.getLongitude();
            st.last = now;
            st.count++;
            st.hidden = hidden;
            RECENT.add(0, st);
            while (RECENT.size() > MAX_RECENT) RECENT.remove(RECENT.size() - 1);
            return st;
        }
    }

    /** Exact callsign+SSID match only, so your other stations (home, iGate, digi) still show. */
    private boolean isOwnCall(String source) {
        if (!aprsdroidCall.isEmpty() && aprsdroidCall.equalsIgnoreCase(source)) return true;
        if (!pocketCall.isEmpty() && pocketCall.equalsIgnoreCase(source)) return true;
        return !typedCall.isEmpty() && typedCall.equalsIgnoreCase(source);
    }
}
