package com.ko6gvh.aprs2tak;

import android.location.Location;
import android.util.Log;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Builds CoT events for ATAK and sends them two ways: to ATAK's UDP input on 127.0.0.1:4242
 * (only works while the phone has a network) and through the {@link LocalTak} server on
 * 127.0.0.1:18087 (works with no network at all). Also APRS symbol parsing.
 */
final class Cot {

    private static final String TAG = "APRS2TAK";

    static final String ATAK_HOST = "127.0.0.1";
    static final int ATAK_PORT = 4242;          // ATAK input "Default" 0.0.0.0:4242:udp
    static final String COT_TYPE = "a-n-G";     // neutral ground, used if no APRS icon
    // Must match the uid in the APRS iconset's iconset.xml (made by make_aprs_iconset.py)
    static final String ICONSET_UID = "3a9d2f4e-7b61-4c58-9e02-5d4b8c1a6f71";
    // Alternate symbols that have overlay versions in the iconset (same list as make_aprs_iconset.py)
    static final String OVERLAY_BASES = "!#%&()-0;=>AEW^_acknsuvyh";
    private static final double UNKNOWN = 9999999.0;

    interface Result {
        void done(boolean ok);
    }

    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor();
    private static DatagramSocket socket;

    /** Sends one CoT event in the background; result (if any) is called on the sender thread. */
    static void send(String xml, Result result) {
        final byte[] data = xml.getBytes(StandardCharsets.UTF_8);
        SENDER.execute(() -> {
            boolean ok = false;
            // 1) the local TAK server: works with Wi-Fi and data off
            try {
                if (LocalTak.publish(xml) > 0) ok = true;
            } catch (Exception e) {
                Log.e(TAG, "Local TAK send failed", e);
            }
            // 2) ATAK's Default UDP input: only while the phone has a network, kept as a backup
            try {
                if (socket == null) socket = new DatagramSocket();
                socket.send(new DatagramPacket(data, data.length,
                        InetAddress.getByName(ATAK_HOST), ATAK_PORT));
                ok = true;
            } catch (Exception e) {
                Log.e(TAG, "UDP send failed", e);
            }
            if (result != null) result.done(ok);
        });
    }

    /** CoT marker for one station. */
    static String build(String uid, String callsign, String remarks, Location loc, char[] sym,
                        int staleMinutes) {
        String icon = sym == null ? null : iconPath(sym[0], sym[1]);
        long now = System.currentTimeMillis();
        String time = cotTime(now);
        String stale = cotTime(now + staleMinutes * 60_000L);
        double hae = loc.hasAltitude() ? loc.getAltitude() : UNKNOWN;
        double ce = loc.hasAccuracy() ? loc.getAccuracy() : UNKNOWN;

        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<event version=\"2.0\"")
                .append(" uid=\"").append(esc(uid)).append("\"")
                // custom-icon markers use "unknown ground", like ATAK's own iconset markers
                .append(" type=\"").append(icon != null ? "a-u-G" : COT_TYPE).append("\"")
                .append(" how=\"m-g\"")
                .append(" time=\"").append(time).append("\"")
                .append(" start=\"").append(time).append("\"")
                .append(" stale=\"").append(stale).append("\">");
        sb.append(String.format(Locale.US,
                "<point lat=\"%.7f\" lon=\"%.7f\" hae=\"%.1f\" ce=\"%.1f\" le=\"%.1f\"/>",
                loc.getLatitude(), loc.getLongitude(), hae, ce, UNKNOWN));
        sb.append("<detail>");
        sb.append("<contact callsign=\"").append(esc(callsign)).append("\"/>");
        if (icon != null) {
            sb.append("<usericon iconsetpath=\"").append(esc(icon)).append("\"/>");
        }
        if (loc.hasBearing() || loc.hasSpeed()) {
            sb.append(String.format(Locale.US, "<track course=\"%.1f\" speed=\"%.2f\"/>",
                    loc.hasBearing() ? loc.getBearing() : 0f,
                    loc.hasSpeed() ? loc.getSpeed() : 0f));
        }
        sb.append("<remarks>").append(esc(remarks)).append("</remarks>");
        sb.append("</detail></event>");
        return sb.toString();
    }

    /** "/-" style text for a symbol, or "??". */
    static String symbolText(char[] sym) {
        return sym == null ? "??" : clean(String.valueOf(sym[0]) + sym[1]);
    }

    /** Removes control characters (Mic-E bytes etc.) for display. */
    static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7f) continue;
            b.append(c);
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- APRS symbols

    /**
     * Finds the APRS symbol in a raw packet ("SRC>DST,PATH:info").
     * Returns {tableChar, codeChar}, or null if it can't be found.
     */
    static char[] parseSymbol(String packet) {
        if (packet == null) return null;
        int colon = packet.indexOf(':');
        if (colon < 0 || colon + 1 >= packet.length()) return null;
        String info = packet.substring(colon + 1);
        try {
            char dti = info.charAt(0);
            switch (dti) {
                case '}':                    // third-party: a whole packet inside
                    return parseSymbol(info.substring(1));
                case '!':
                case '=':                    // position, no timestamp
                    return positionSymbol(info, 1);
                case '/':
                case '@':                    // position with 7-char timestamp
                    return positionSymbol(info, 8);
                case ';':                    // object: 9-char name, * or _, timestamp
                    return positionSymbol(info, 18);
                case ')': {                  // item: 3-9 char name ending in ! or _
                    int i = 1;
                    while (i < info.length() && i <= 10
                            && info.charAt(i) != '!' && info.charAt(i) != '_') i++;
                    return positionSymbol(info, i + 1);
                }
                case '`':
                case '\'':
                case 0x1c:
                case 0x1d:                   // Mic-E: code at [7], table at [8]
                    return new char[]{info.charAt(8), info.charAt(7)};
                default:
                    return null;
            }
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
    }

    /** Position data starting at p: uncompressed (digits) or compressed (base-91). */
    private static char[] positionSymbol(String s, int p) {
        char first = s.charAt(p);
        if (Character.isDigit(first) || first == ' ') {
            // DDMM.mmN T DDDMM.mmW C
            return new char[]{s.charAt(p + 8), s.charAt(p + 18)};
        }
        // compressed: T YYYY XXXX C
        return new char[]{first, s.charAt(p + 9)};
    }

    /** Icon path inside the APRS iconset, or null for an unknown symbol. */
    static String iconPath(char table, char code) {
        if (code < '!' || code > '~') return null;
        String c3 = String.format(Locale.US, "%03d", (int) code);
        if (table == '/') {
            return ICONSET_UID + "/Primary/P" + c3 + ".png";
        }
        if (table == '\\') {
            return ICONSET_UID + "/Alternate/A" + c3 + ".png";
        }
        // overlay: the table position holds a character drawn on an alternate symbol
        char overlay;
        if (Character.isDigit(table) || (table >= 'A' && table <= 'Z')) {
            overlay = table;
        } else if (table >= 'a' && table <= 'j') {
            overlay = (char) ('0' + (table - 'a'));   // compressed format: a-j = 0-9
        } else {
            return null;
        }
        if (OVERLAY_BASES.indexOf(code) >= 0) {
            return ICONSET_UID + "/Overlay/O" + c3 + overlay + ".png";
        }
        return ICONSET_UID + "/Alternate/A" + c3 + ".png";   // no overlay version: plain symbol
    }

    static String cotTime(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(ms));
    }

    /** XML-escapes text and drops control characters XML 1.0 can't contain
     *  (Mic-E packets carry raw bytes like 0x1c that would make ATAK reject the event). */
    static String esc(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 && c != '\n' && c != '\r' && c != '\t') continue;
            if (c == 0x7f || c == 0xfffe || c == 0xffff) continue;
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&apos;"); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

}
