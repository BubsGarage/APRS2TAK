package com.ko6gvh.aprs2tak;

import static com.ko6gvh.aprs2tak.HrlTheme.ALERT;
import static com.ko6gvh.aprs2tak.HrlTheme.DIM;
import static com.ko6gvh.aprs2tak.HrlTheme.FRAME;
import static com.ko6gvh.aprs2tak.HrlTheme.HOT;
import static com.ko6gvh.aprs2tak.HrlTheme.LOGO0;
import static com.ko6gvh.aprs2tak.HrlTheme.LOGO1;
import static com.ko6gvh.aprs2tak.HrlTheme.LOGO2;
import static com.ko6gvh.aprs2tak.HrlTheme.LOGO3;
import static com.ko6gvh.aprs2tak.HrlTheme.LOGO4;
import static com.ko6gvh.aprs2tak.HrlTheme.SEC0;
import static com.ko6gvh.aprs2tak.HrlTheme.STN;
import static com.ko6gvh.aprs2tak.HrlTheme.STN_OLD;
import static com.ko6gvh.aprs2tak.HrlTheme.SUB;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends AppCompatActivity {

    static final String PREFS = "aprs2tak";
    static final String KEY_CALL = "mycall";
    static final String KEY_STALE = "staleMinutes";
    static final String KEY_THEME = "theme";
    static final String KEY_CRT = "crt";
    static final String KEY_AUTOSTART = "autostart";
    static final String KEY_SOURCE = "source";        // aprsdroid, pocketpacket or both
    static final int DEFAULT_STALE = 30;
    static final int MAX_STALE = 1440;
    static final int[] STALE_STEPS = {5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720, 1440};

    static final String GITHUB = "https://github.com/BubsGarage/APRS2TAK";
    static final String GITHUB_RELEASES = GITHUB + "/releases/latest";
    static final String REPO = "BubsGarage/APRS2TAK";

    // update check (GitHub releases)
    static final String KEY_UPD_AUTO = "updAuto";       // check once a day when the app opens (default on)
    static final String KEY_UPD_LAST = "updLast";       // when we last asked GitHub (ms)
    static final String KEY_UPD_TRY = "updTry";         // when we last tried, even if it failed (ms)
    static final String KEY_UPD_VER = "updVer";         // newest version GitHub has ("1.5")
    static final String KEY_UPD_APK = "updApk";         // its APK download link
    static final String KEY_UPD_PAGE = "updPage";       // its release page
    static final String KEY_UPD_NOTES = "updNotes";     // its release notes
    static final String KEY_UPD_SKIP = "updSkip";       // "Not now" hides the main-screen banner for this version
    static final String KEY_RAN_VER = "ranVersion";     // version that last ran, to say "Updated to vX" once
    private static final long UPD_EVERY = 24L * 3600 * 1000;
    private static final long UPD_RETRY = 3600L * 1000;     // after a failed check (offline), wait an hour
    private boolean updChecking = false;

    // in-app update download: the app fetches the APK itself, then hands it to Android's installer
    private static final int DL_IDLE = 0, DL_RUNNING = 1, DL_READY = 2, DL_FAILED = 3;
    private int dlState = DL_IDLE;
    private String dlVer = "";
    private long dlDone = 0, dlTotal = -1, dlLastDraw = 0;
    private String dlError = "";
    private File dlFile = null;
    private AtomicBoolean dlCancel = null;
    private boolean installPending = false;     // waiting for "Allow from this source"
    static final String APRSDROID_PKG = "org.aprsdroid.app";
    static final String POCKETPACKET_PKG = "com.bubsgarage.pocketpacket";
    static final String[] ATAK_PKGS = {"com.atakmap.app.civ", "com.atakmap.app"};

    private static final int COLS = TermView.COLS;
    private static final int W = COLS - 4;           // usable width inside a ║ frame ║

    private static final int ST_OK = 0, ST_FAIL = 1, ST_INFO = 2, ST_UNKNOWN = 3;

    private static boolean booted = false;            // boot splash once per app start

    private SharedPreferences prefs;
    private HrlTheme theme;
    private boolean crt;
    private Typeface regular, bold;
    private TermView body, footer;
    private ScrollView scroll;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String> stack = new ArrayDeque<>();
    private String screen = "main";

    private String message = "";
    private int messageTok = HOT;
    private long messageUntil = 0;

    // boot animation state
    private boolean booting = false;
    private int bootPhase = 0;
    private TermView.Img splashImg;
    private final List<String> biosText = new ArrayList<>();
    private final List<String> biosTag = new ArrayList<>();
    private final List<Integer> biosTagTok = new ArrayList<>();
    private int typed = 0;

    // ================================================================ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        theme = HrlTheme.byName(prefs.getString(KEY_THEME, HrlTheme.DEFAULT));
        crt = prefs.getBoolean(KEY_CRT, false);
        regular = ResourcesCompat.getFont(this, R.font.dejavu_sans_mono);
        bold = ResourcesCompat.getFont(this, R.font.dejavu_sans_mono_bold);
        if (regular == null) regular = Typeface.MONOSPACE;
        if (bold == null) bold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        Logos.load(this);

        Window win = getWindow();
        win.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(win, win.getDecorView());
        ic.setAppearanceLightStatusBars(false);
        ic.setAppearanceLightNavigationBars(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setBackgroundColor(Color.BLACK);
        body = new TermView(this, regular, bold);
        scroll.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        footer = new TermView(this, regular, bold);

        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (booting) {
                    finishBoot();
                } else if (!stack.isEmpty()) {
                    screen = stack.pop();
                    render(true);
                } else {
                    finish();
                }
            }
        });

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        boolean starting = false;
        if (prefs.getBoolean(KEY_AUTOSTART, true) && !BridgeService.running) {
            startBridge();
            starting = true;
        }

        if (!booted) {
            booted = true;
            startBoot(starting);
        } else {
            render(true);
        }
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!booting) {
                if (screen.equals("main") || screen.equals("stations") || screen.equals("check")
                        || screen.startsWith("station:")) {
                    render(false);
                } else {
                    renderFooter();
                }
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (!booting) render(false);
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
        long nowMs = System.currentTimeMillis();
        if (prefs.getBoolean(KEY_UPD_AUTO, true)
                && nowMs - prefs.getLong(KEY_UPD_LAST, 0) > UPD_EVERY
                && nowMs - prefs.getLong(KEY_UPD_TRY, 0) > UPD_RETRY) checkForUpdates(false);
        if (installPending && dlState == DL_READY) {
            // back from Android's "Install unknown apps" screen
            if (getPackageManager().canRequestPackageInstalls()) {
                installUpdate();
            } else {
                installPending = false;
                showMessage("Installing isn't allowed yet. Tap Install to try again.", ALERT);
            }
        }
        if (dlState == DL_IDLE && updateVersion().isEmpty()) clearUpdateFiles();   // tidy up after updating
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    // ================================================================ navigation and drawing

    private void go(String s) {
        stack.push(screen);
        screen = s;
        render(true);
    }

    private void render(boolean toTop) {
        List<TermView.Row> rows = new ArrayList<>();
        List<TermView.Img> imgs = new ArrayList<>();
        if (screen.equals("main")) buildMain(rows, imgs);
        else if (screen.equals("stations")) buildStations(rows, imgs);
        else if (screen.startsWith("station:")) buildStation(rows, imgs, screen.substring(8));
        else if (screen.equals("themes")) buildThemes(rows, imgs);
        else if (screen.equals("keep")) buildKeep(rows, imgs);
        else if (screen.equals("check")) buildCheck(rows, imgs);
        else if (screen.startsWith("help:")) buildHelp(rows, imgs, screen.substring(5));
        else if (screen.equals("update")) buildUpdate(rows, imgs);
        else buildMain(rows, imgs);
        body.setTheme(theme, crt);
        body.setMinRows(0);
        body.setContent(rows, imgs);
        if (toTop) scroll.scrollTo(0, 0);
        renderFooter();
    }

    private void renderFooter() {
        List<TermView.Row> f = new ArrayList<>();
        if (!message.isEmpty() && System.currentTimeMillis() < messageUntil) {
            for (String line : wrap(message, COLS - 2)) f.add(center(line, messageTok, true));
        } else {
            message = "";
            f.add(new TermView.Row());
        }
        String hint;
        if (booting) hint = "TAP TO SKIP";
        else if (screen.equals("main")) hint = "TAP AN ITEM    BACK = EXIT";
        else hint = "TAP AN ITEM    [ BACK = MENU ]";
        TermView.Row h = center(hint, DIM, true);
        if (!booting && !screen.equals("main")) {
            h.tap = col -> getOnBackPressedDispatcher().onBackPressed();
            h.pressTok = DIM;
        } else {
            h.noPress();
        }
        f.add(h);
        footer.setTheme(theme, false);
        footer.setContent(f, null);
    }

    private void showMessage(String text, int tok) {
        message = text;
        messageTok = tok;
        messageUntil = System.currentTimeMillis() + 6000;
        renderFooter();
        handler.postDelayed(this::renderFooter, 6100);
    }

    // ================================================================ main menu

    private static final String[][] BANNER = {
            {"A", " ██ ", "█  █", "████", "█  █", "█  █"},
            {"P", "███ ", "█  █", "███ ", "█   ", "█   "},
            {"R", "███ ", "█  █", "███ ", "█ █ ", "█  █"},
            {"S", " ███", "█   ", " ██ ", "   █", "███ "},
            {"2", "███ ", "   █", " ██ ", "█   ", "████"},
            {"T", "████", " ██ ", " ██ ", " ██ ", " ██ "},
            {"K", "█  █", "█ █ ", "██  ", "█ █ ", "█  █"},
    };

    private static String glyph(char c, int row) {
        for (String[] g : BANNER) if (g[0].charAt(0) == c) return g[row + 1];
        return "    ";
    }

    private void banner(List<TermView.Row> rows, String word) {
        int[] toks = {LOGO0, LOGO1, LOGO2, LOGO3, LOGO4};
        for (int i = 0; i < 5; i++) {
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < word.length(); k++) {
                if (k > 0) sb.append(' ');
                sb.append(glyph(word.charAt(k), i));
            }
            String line = sb.toString();
            int pad = Math.max(0, (COLS - line.length()) / 2);
            rows.add(new TermView.Row().add(spaces(pad), SEC0).add(line, toks[i]));
        }
    }

    private void buildMain(List<TermView.Row> rows, List<TermView.Img> imgs) {
        String call = prefs.getString(KEY_CALL, "");
        int stale = prefs.getInt(KEY_STALE, DEFAULT_STALE);
        boolean run = BridgeService.running;

        rows.add(new TermView.Row());
        imgs.add(new TermView.Img(Logos.badge(theme), 1, 1, 12, 6));
        rows.add(indent(14).add(" APRS2TAK ", HOT, true, true));
        rows.add(indent(14).add("APRS ► ATAK bridge", SUB));
        rows.add(indent(14).add(utcClock(), HOT));
        rows.add(indent(14).add(localClock(), SUB));
        rows.add(indent(14).add(fit((call.isEmpty() ? "NO CALLSIGN" : call) + "  ·  v" + versionName(), 30), SUB));
        rows.add(new TermView.Row());
        rows.add(new TermView.Row());
        banner(rows, "APRS2TAK");
        rows.add(center("═══ by Bub's Garage ═══", SUB, true));
        rows.add(new TermView.Row());
        String upd = updateVersion();
        if (!upd.isEmpty() && !upd.equals(prefs.getString(KEY_UPD_SKIP, ""))) {
            TermView.Row ur = center("► UPDATE v" + upd + " READY · TAP ◄", ALERT, true);
            ur.tap = c -> go("update");
            ur.pressTok = SEC0;
            rows.add(ur);
            rows.add(new TermView.Row());
        }

        // STATUS panel
        List<TermView.Row> st = new ArrayList<>();
        st.add(label("BRIDGE").add(run ? "[RUNNING]" : "[STOPPED]", run ? HOT : ALERT));
        st.add(atakLinkRow(run));
        st.add(meshRow());
        st.add(label("SOURCE").add(sourceName(BridgeService.source(this)), SEC0, false));
        st.add(label("SENT").add(BridgeService.forwarded + " stations", SEC0, false));
        if (BridgeService.lastTime > 0) {
            st.add(label("LAST").add(fit(BridgeService.lastCall, 12), STN)
                    .add("  ·  " + hms(BridgeService.lastTime), SEC0, false));
        } else {
            st.add(label("LAST").add("nothing yet", DIM));
        }
        st.add(label("HIDING").add(call.isEmpty() ? "nobody (CONFIG 1)" : call, call.isEmpty() ? DIM : SEC0, false));
        st.add(label("KEEP").add(staleLong(stale) + " after last beacon", SEC0, false));
        panel(rows, "STATUS", SEC0, st);

        // [B] BRIDGE
        int s0 = HrlTheme.sec(0);
        List<TermView.Row> b = new ArrayList<>();
        b.add(item(s0, 1, "Bridge", SEC0, run ? "[RUNNING]" : "[OFF]", run ? HOT : DIM, c -> toggleBridge()));
        b.add(item(s0, 2, "Send test marker", SEC0, null, HOT, c -> sendTestMarker()));
        b.add(item(s0, 3, "Recent stations", SEC0, "[" + BridgeService.stationCount() + "]", HOT, c -> go("stations")));
        boolean mesh = MeshCast.enabled(this);
        b.add(item(s0, 4, "Share on mesh", SEC0, mesh ? "[ON]" : "[OFF]", mesh ? HOT : DIM, c -> toggleMesh()));
        b.add(item(s0, 5, "Mesh address", SEC0, MeshCast.address(this), SUB, c -> editMesh()));
        section(rows, s0, 'B', "BRIDGE", b);

        // [O] OPEN
        int s1 = HrlTheme.sec(1);
        boolean hasAd = installed(APRSDROID_PKG);
        boolean hasPp = installed(POCKETPACKET_PKG);
        boolean hasAtak = atakPkg() != null;
        List<TermView.Row> o = new ArrayList<>();
        o.add(item(s1, 1, "APRSdroid", hasAd ? SEC0 : DIM, hasAd ? null : "n/a", DIM, c -> openAprsdroid()));
        o.add(item(s1, 2, "ATAK", hasAtak ? SEC0 : DIM, hasAtak ? null : "n/a", DIM, c -> openAtak()));
        o.add(item(s1, 3, "PocketPacket", hasPp ? SEC0 : DIM, hasPp ? null : "n/a", DIM, c -> openPocketPacket()));
        section(rows, s1, 'O', "OPEN", o);

        // [C] CONFIG
        int s2 = HrlTheme.sec(2);
        boolean batOk = batteryOk();
        boolean auto = prefs.getBoolean(KEY_AUTOSTART, true);
        final String keepTag = "◄ " + staleShort(stale) + " ►";
        List<TermView.Row> cf = new ArrayList<>();
        cf.add(item(s2, 1, "My callsign", SEC0, call.isEmpty() ? "none" : call, call.isEmpty() ? DIM : SUB,
                c -> editCallsign()));
        cf.add(item(s2, 2, "Keep on map", SEC0, keepTag, HOT, c -> keepTap(c, keepTag)));
        cf.add(item(s2, 3, "Color theme", SEC0, theme.name, SUB, c -> go("themes")));
        cf.add(item(s2, 4, "CRT scan lines", SEC0, crt ? "[ON]" : "[OFF]", crt ? HOT : DIM, c -> toggleCrt()));
        cf.add(item(s2, 5, "Auto-start bridge", SEC0, auto ? "[ON]" : "[OFF]", auto ? HOT : DIM, c -> toggleAuto()));
        cf.add(item(s2, 6, "Battery", SEC0, batOk ? "[OK]" : "[FIX]", batOk ? HOT : ALERT, c -> fixBattery()));
        cf.add(item(s2, 7, "APRS source", SEC0, sourceName(BridgeService.source(this)), SUB, c -> cycleSource()));
        String uv = updateVersion();
        cf.add(item(s2, 8, "Updates", SEC0, updChecking ? "[CHECKING]" : uv.isEmpty() ? "[CHECK]" : "[v" + uv + " NEW]",
                uv.isEmpty() ? DIM : ALERT, c -> { if (updateVersion().isEmpty()) checkForUpdates(true); else go("update"); }));
        boolean ua = prefs.getBoolean(KEY_UPD_AUTO, true);
        cf.add(item(s2, 9, "Auto update check", SEC0, ua ? "[DAILY]" : "[OFF]", ua ? HOT : DIM, c -> {
            prefs.edit().putBoolean(KEY_UPD_AUTO, !prefs.getBoolean(KEY_UPD_AUTO, true)).apply();
            render(false);
        }));
        section(rows, s2, 'C', "CONFIG", cf);

        // [H] HELP
        int s3 = HrlTheme.sec(3);
        List<TermView.Row> hl = new ArrayList<>();
        for (int i = 0; i < HelpText.IDS.length; i++) {
            final String id = HelpText.IDS[i];
            hl.add(item(s3, i + 1, HelpText.MENU[i], SEC0, null, HOT,
                    c -> go(id.equals("check") ? "check" : "help:" + id)));
        }
        section(rows, s3, 'H', "HELP", hl);
        rows.add(new TermView.Row());
    }

    private void keepTap(int col, String tag) {
        int left = COLS - 2 - tag.length();     // column of ◄
        int right = COLS - 3;                    // column of ►
        int stale = prefs.getInt(KEY_STALE, DEFAULT_STALE);
        if (col >= left - 1 && col <= left + 1) setStale(stepStale(stale, -1));
        else if (col >= right - 1) setStale(stepStale(stale, +1));
        else go("keep");
    }

    private static int stepStale(int cur, int dir) {
        int idx = 0;
        for (int i = 0; i < STALE_STEPS.length; i++) if (STALE_STEPS[i] <= cur) idx = i;
        idx = Math.max(0, Math.min(STALE_STEPS.length - 1, idx + dir));
        return STALE_STEPS[idx];
    }

    private void setStale(int m) {
        m = Math.max(1, Math.min(MAX_STALE, m));
        prefs.edit().putInt(KEY_STALE, m).apply();
        render(false);
        showMessage("Stations stay " + staleLong(m) + " after last beacon", HOT);
    }

    // ================================================================ tool pages

    private void pageHeader(List<TermView.Row> rows, List<TermView.Img> imgs, String title, String desc) {
        String call = prefs.getString(KEY_CALL, "");
        rows.add(new TermView.Row());
        imgs.add(new TermView.Img(Logos.badge(theme), 1, 1, 8, 4));
        rows.add(indent(10).add(" " + title + " ", HOT, true, true));
        rows.add(indent(10).add(fit(desc, COLS - 10), SUB));
        rows.add(indent(10).add(utcClock(), HOT));
        rows.add(indent(10).add(fit((call.isEmpty() ? "APRS2TAK" : call) + "  ·  v" + versionName(), COLS - 10), SUB));
        rows.add(new TermView.Row());
    }

    /** Wraps content rows (each at most W wide) in the double-line HRL frame. */
    private void frame(List<TermView.Row> rows, List<TermView.Row> content) {
        rows.add(new TermView.Row().add("╔═╡", FRAME).add(" HRL ", HOT, true, true).add("╞", FRAME)
                .add("▰", LOGO3).add("▰", LOGO2).add("▰", LOGO1).add(rep('═', COLS - 13) + "╗", FRAME));
        for (TermView.Row c : content) {
            TermView.Row r = new TermView.Row().add("║ ", FRAME);
            r.spans.addAll(c.spans);
            r.add(spaces(Math.max(0, COLS - 3 - c.length())), FRAME).add("║", FRAME);
            r.tap = c.tap;
            r.pressTok = c.pressTok;
            if (c.pressTo == 0) r.noPress();
            else {
                r.pressFrom = 1;
                r.pressTo = COLS - 1;
            }
            rows.add(r);
        }
        rows.add(new TermView.Row().add("╚" + rep('═', COLS - 2) + "╝", FRAME));
        rows.add(new TermView.Row());
    }

    private void buildHelp(List<TermView.Row> rows, List<TermView.Img> imgs, String id) {
        pageHeader(rows, imgs, HelpText.title(id), HelpText.desc(id));
        frame(rows, helpRows(HelpText.page(id)));
    }

    private List<TermView.Row> helpRows(String[] lines) {
        List<TermView.Row> out = new ArrayList<>();
        out.add(new TermView.Row());
        for (String l : lines) {
            if (l.isEmpty()) {
                out.add(new TermView.Row());
            } else if (l.startsWith("# ")) {
                String t = " " + l.substring(2) + " ";
                out.add(new TermView.Row().add(spaces(Math.max(0, (W - t.length()) / 2)), SEC0)
                        .add(t, HOT, true, true));
                out.add(new TermView.Row());
            } else if (l.startsWith("@")) {
                int bar = l.indexOf('|');
                final String act = l.substring(1, bar);
                String label = fit(l.substring(bar + 1), W - 8);
                TermView.Row r = new TermView.Row().add(" ► ", HOT).add("[ " + label + " ]", HOT);
                r.tap = c -> action(act);
                r.pressTok = SEC0;
                out.add(r);
            } else if (l.startsWith("- ")) {
                addWrapped(out, l.substring(2), "· ", HOT, SEC0, false);
            } else if (l.startsWith("> ")) {
                addWrapped(out, l.substring(2), "► ", HOT, HOT, true);
            } else if (l.startsWith("! ")) {
                addWrapped(out, l.substring(2), "! ", ALERT, ALERT, true);
            } else if (l.length() > 2 && Character.isDigit(l.charAt(0)) && l.indexOf(". ") > 0
                    && l.indexOf(". ") <= 2) {
                int dot = l.indexOf(". ");
                addWrapped(out, l.substring(dot + 2), l.substring(0, dot + 1) + " ", HOT, SEC0, false);
            } else {
                for (String w : wrap(l, W)) out.add(new TermView.Row().add(w, SEC0, false));
            }
        }
        out.add(new TermView.Row());
        for (TermView.Row r : out) if (r.tap == null) r.noPress();
        return out;
    }

    private void addWrapped(List<TermView.Row> out, String text, String prefix, int prefixTok, int textTok,
                            boolean bold) {
        List<String> lines = wrap(text, W - prefix.length());
        for (int i = 0; i < lines.size(); i++) {
            TermView.Row r = new TermView.Row();
            if (i == 0) r.add(prefix, prefixTok, true);
            else r.add(spaces(prefix.length()), prefixTok);
            r.add(lines.get(i), textTok, bold);
            out.add(r);
        }
    }

    private void action(String a) {
        switch (a) {
            case "test": sendTestMarker(); break;
            case "check": go("check"); break;
            case "github": openUrl(GITHUB); break;
            case "release": openUrl(GITHUB_RELEASES); break;
            case "aprsdroid": openAprsdroid(); break;
            case "pocketpacket": openPocketPacket(); break;
            case "source": cycleSource(); break;
            case "atak": openAtak(); break;
            case "battery": fixBattery(); break;
            case "notif": fixNotifications(); break;
            case "startbridge": startBridge(); handler.postDelayed(() -> render(false), 400); break;
            case "callsign": editCallsign(); break;
            case "mesh": toggleMesh(); break;
            case "meshaddr": editMesh(); break;
            default:
                if (a.startsWith("help:")) go(a);
                break;
        }
    }

    // ---------------------------------------------------------------- system check

    private static final class Check {
        final String label, value, fix;
        final int status;

        Check(String label, String value, int status, String fix) {
            this.label = label;
            this.value = value;
            this.status = status;
            this.fix = fix;
        }
    }

    private List<Check> runChecks(boolean bridgeStarting) {
        List<Check> l = new ArrayList<>();
        String src = BridgeService.source(this);
        boolean useAd = !src.equals(BridgeService.SRC_POCKETPACKET);
        boolean usePp = !src.equals(BridgeService.SRC_APRSDROID);
        boolean ad = installed(APRSDROID_PKG);
        boolean pp = installed(POCKETPACKET_PKG);
        l.add(new Check("APRS source", sourceName(src), ST_INFO, "source"));
        if (src.equals(BridgeService.SRC_BOTH)) {
            // either app will do
            boolean any = ad || pp;
            l.add(new Check("APRS app", ad && pp ? "both installed" : ad ? "APRSdroid" : pp ? "PocketPacket" : "none installed",
                    any ? ST_OK : ST_FAIL, any ? null : "aprsdroid"));
        } else if (useAd) {
            l.add(new Check("APRSdroid", ad ? "installed" : "not installed", ad ? ST_OK : ST_FAIL,
                    ad ? null : "aprsdroid"));
        } else {
            l.add(new Check("PocketPacket", pp ? "installed" : "not installed", pp ? ST_OK : ST_FAIL,
                    pp ? null : "pocketpacket"));
        }
        boolean atak = atakPkg() != null;
        l.add(new Check("ATAK", atak ? "installed" : "not found", atak ? ST_OK : ST_FAIL, atak ? null : "atak"));
        l.add(new Check("APRS iconset", "use test marker", ST_UNKNOWN, "test"));
        if (BridgeService.running) {
            int n = LocalTak.clients();
            String err = LocalTak.error;
            l.add(new Check("ATAK link", n > 0 ? "connected" : err != null ? "port 18087 busy"
                    : LocalTak.listening() ? "not connected" : "starting",
                    n > 0 ? ST_OK : ST_FAIL, n > 0 ? null : "help:atak"));
        } else {
            l.add(new Check("ATAK link", "bridge stopped", ST_FAIL, "startbridge"));
        }
        if (!MeshCast.enabled(this)) {
            l.add(new Check("Mesh share", "off", ST_INFO, "mesh"));
        } else if (!MeshCast.permissionOk(this)) {
            l.add(new Check("Mesh share", "no permission", ST_FAIL, "mesh"));
        } else {
            String ifc = MeshCast.findInterface(this);
            l.add(new Check("Mesh share", ifc == null ? "no Wi-Fi" : "on, " + ifc, ifc == null ? ST_FAIL : ST_OK,
                    ifc == null ? "help:atak" : null));
        }
        boolean run = BridgeService.running || bridgeStarting;
        l.add(new Check("Bridge", BridgeService.running ? "running" : (bridgeStarting ? "starting" : "stopped"),
                run ? ST_OK : ST_FAIL, run ? null : "startbridge"));
        boolean notif = NotificationManagerCompat.from(this).areNotificationsEnabled();
        l.add(new Check("Notifications", notif ? "allowed" : "blocked", notif ? ST_OK : ST_FAIL,
                notif ? null : "notif"));
        boolean bat = batteryOk();
        l.add(new Check("Battery", bat ? "unrestricted" : "restricted", bat ? ST_OK : ST_FAIL,
                bat ? null : "battery"));
        String call = prefs.getString(KEY_CALL, "");
        l.add(new Check("Callsign", call.isEmpty() ? "not set" : call, call.isEmpty() ? ST_INFO : ST_OK,
                "callsign"));
        if (useAd) {
            long h = BridgeService.lastHeardAprsdroid;
            l.add(new Check("APRSdroid data", h > 0 ? ago(h) : "none yet", h > 0 ? ST_OK : ST_INFO, null));
        }
        if (usePp) {
            long h = BridgeService.lastHeardPocket;
            l.add(new Check("PocketPkt data", h > 0 ? ago(h) : "none yet", h > 0 ? ST_OK : ST_INFO, null));
        }
        return l;
    }

    private static String tagText(int st) {
        switch (st) {
            case ST_OK: return "[ OK ]";
            case ST_FAIL: return "[FAIL]";
            case ST_INFO: return "[ -- ]";
            default: return "[ ?? ]";
        }
    }

    private static int tagTok(int st) {
        if (st == ST_OK) return HOT;
        if (st == ST_FAIL) return ALERT;
        return DIM;
    }

    private static String dots(String label, int width) {
        StringBuilder sb = new StringBuilder(label).append(' ');
        while (sb.length() < width) sb.append('.');
        return sb.substring(0, width);
    }

    private void buildCheck(List<TermView.Row> rows, List<TermView.Img> imgs) {
        pageHeader(rows, imgs, "SYSTEM CHECK", "What this phone can tell us");
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        int fails = 0;
        for (Check k : runChecks(false)) {
            if (k.status == ST_FAIL) fails++;
            TermView.Row r = new TermView.Row().add(dots(k.label, 15) + " ", SEC0)
                    .add(pad(fit(k.value, 18), 18), k.status == ST_FAIL ? ALERT : SEC0, k.status == ST_FAIL)
                    .add(tagText(k.status), tagTok(k.status));
            if (k.fix != null) {
                final String fx = k.fix;
                r.tap = col -> action(fx);
                r.pressTok = SEC0;
            } else {
                r.noPress();
            }
            c.add(r);
        }
        c.add(new TermView.Row());
        String[] notes = {
                fails == 0 ? "> Everything this app can check looks good." : "! " + fails + " problem"
                        + (fails == 1 ? "" : "s") + " found. Tap a [FAIL] line to fix it.",
                "",
                "This app can't see inside ATAK, so it can't check the APRS iconset. The test "
                        + "marker does: a real APRS symbol in ATAK means everything works.",
                "@test|Send test marker",
                "@help:trouble|Troubleshooting",
        };
        for (TermView.Row r : helpRowsNoPad(notes)) c.add(r);
        frame(rows, c);
    }

    /** Help-markup rows without the leading/trailing blank row. */
    private List<TermView.Row> helpRowsNoPad(String[] notes) {
        List<TermView.Row> out = helpRows(notes);
        if (!out.isEmpty()) out.remove(0);
        if (!out.isEmpty()) out.remove(out.size() - 1);
        return out;
    }

    // ---------------------------------------------------------------- stations

    private void buildStations(List<TermView.Row> rows, List<TermView.Img> imgs) {
        List<BridgeService.Station> list = BridgeService.recent();
        pageHeader(rows, imgs, "STATIONS", list.size() + " heard since the bridge started");
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        if (list.isEmpty()) {
            String[] none = {
                    "No stations yet.",
                    "",
                    "- Start APRSdroid (check its Log shows Received lines), or PocketPacket in APRS mode.",
                    "- Check APRS source (CONFIG 7) matches the app you use.",
                    "- Check the bridge is RUNNING on the main menu.",
                    "@check|Run system check",
            };
            for (TermView.Row r : helpRowsNoPad(none)) c.add(r);
        } else {
            c.add(new TermView.Row().add(pad("CALL", 11) + " SYM  LAST       HEARD", DIM).noPress());
            long now = System.currentTimeMillis();
            for (BridgeService.Station s : list) {
                boolean old = now - s.last > 30 * 60_000L;
                TermView.Row r = new TermView.Row()
                        .add(pad(fit(s.call, 11), 11), s.hidden ? DIM : (old ? STN_OLD : STN))
                        .add(" " + pad(s.symbol, 4) + " ", SEC0, false)
                        .add(hms(s.last), SEC0, false)
                        .add(s.hidden ? "   (you)" : "   " + s.count + "x", s.hidden ? DIM : SUB, false);
                final String call = s.call;
                r.tap = col -> go("station:" + call);
                r.pressTok = SEC0;
                c.add(r);
            }
            c.add(new TermView.Row());
            String[] note = {"Tap a station for its details and raw packet. Bright = heard in the last "
                    + "30 min, dim = older, grey = hidden (your callsign)."};
            for (TermView.Row r : helpRowsNoPad(note)) c.add(r);
        }
        frame(rows, c);
    }

    private void buildStation(List<TermView.Row> rows, List<TermView.Img> imgs, String call) {
        BridgeService.Station s = null;
        for (BridgeService.Station x : BridgeService.recent()) if (x.call.equals(call)) s = x;
        pageHeader(rows, imgs, fit(call, 20), "Station details");
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        if (s == null) {
            c.add(new TermView.Row().add("No longer in the recent list.", DIM).noPress());
        } else {
            c.add(label("CALL").add(s.call, STN).noPress());
            if (s.source != null && !s.source.equalsIgnoreCase(s.call)) {
                c.add(label("FROM").add(s.source + " (object)", SEC0, false).noPress());
            }
            c.add(label("SYMBOL").add(s.symbol, SEC0, false).noPress());
            if (s.via != null) c.add(label("VIA").add(s.via, SEC0, false).noPress());
            c.add(label("LAT").add(String.format(Locale.US, "%.5f", s.lat), SEC0, false).noPress());
            c.add(label("LON").add(String.format(Locale.US, "%.5f", s.lon), SEC0, false).noPress());
            c.add(label("FIRST").add(hms(s.first), SEC0, false).noPress());
            c.add(label("LAST").add(hms(s.last) + "  (" + ago(s.last) + ")", SEC0, false).noPress());
            c.add(label("HEARD").add(s.count + " times", SEC0, false).noPress());
            c.add(label("ATAK").add(s.hidden ? "hidden (your callsign)" : "sent", s.hidden ? DIM : HOT).noPress());
            c.add(new TermView.Row());
            String t = " RAW PACKET ";
            c.add(new TermView.Row().add(spaces((W - t.length()) / 2), SEC0).add(t, HOT, true, true).noPress());
            c.add(new TermView.Row());
            String p = s.packet == null ? "" : s.packet;
            for (int i = 0; i < p.length(); i += W) {
                c.add(new TermView.Row().add(p.substring(i, Math.min(p.length(), i + W)), SEC0, false).noPress());
            }
        }
        c.add(new TermView.Row());
        frame(rows, c);
    }

    // ---------------------------------------------------------------- theme and keep pickers

    private void buildThemes(List<TermView.Row> rows, List<TermView.Img> imgs) {
        pageHeader(rows, imgs, "COLOR THEME", "Pick a look. Default: dark orange");
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        for (final HrlTheme t : HrlTheme.ALL) {
            boolean cur = t.name.equals(theme.name);
            TermView.Row r = new TermView.Row().add(cur ? "[x] " : "[ ] ", cur ? HOT : SEC0)
                    .addRgb("█", t.color(LOGO0)).addRgb("█", t.color(LOGO2)).addRgb("█", t.color(LOGO4))
                    .add(" " + t.name.toUpperCase(Locale.US), cur ? HOT : SEC0, cur);
            r.tap = col -> setTheme(t);
            r.pressTok = SEC0;
            c.add(r);
            TermView.Row n = new TermView.Row().add("        " + t.note, SUB, false);
            n.tap = col -> setTheme(t);
            n.pressTok = SEC0;
            c.add(n);
        }
        c.add(new TermView.Row());
        frame(rows, c);
    }

    private void setTheme(HrlTheme t) {
        theme = t;
        prefs.edit().putString(KEY_THEME, t.name).apply();
        render(false);
        showMessage("Theme: " + t.name, HOT);
    }

    private void buildKeep(List<TermView.Row> rows, List<TermView.Img> imgs) {
        pageHeader(rows, imgs, "KEEP ON MAP", "Time after a station's last beacon");
        int cur = prefs.getInt(KEY_STALE, DEFAULT_STALE);
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        for (final int m : STALE_STEPS) {
            boolean sel = m == cur;
            TermView.Row r = new TermView.Row().add(sel ? "[x] " : "[ ] ", sel ? HOT : SEC0)
                    .add(staleLong(m), sel ? HOT : SEC0, sel);
            r.tap = col -> {
                prefs.edit().putInt(KEY_STALE, m).apply();
                render(false);
                showMessage("Stations stay " + staleLong(m) + " after last beacon", HOT);
            };
            r.pressTok = SEC0;
            c.add(r);
        }
        c.add(new TermView.Row());
        String[] note = {"Each station picks up a new time on its next beacon."};
        for (TermView.Row r : helpRowsNoPad(note)) c.add(r);
        frame(rows, c);
    }

    // ================================================================ boot: splash + BIOS check

    private void startBoot(boolean bridgeStarting) {
        booting = true;
        bootPhase = 0;
        List<TermView.Row> rows = new ArrayList<>();
        for (int i = 0; i < 24; i++) rows.add(skipRow());
        List<TermView.Img> imgs = new ArrayList<>();
        splashImg = new TermView.Img(Logos.logo(theme), 1, 5, COLS - 2, 13);
        splashImg.reveal = 0f;
        imgs.add(splashImg);
        body.setTheme(theme, crt);
        body.setContent(rows, imgs);
        renderFooter();

        biosText.clear();
        biosTag.clear();
        biosTagTok.clear();
        addBios("  APRS2TAK  BIOS v" + versionName() + "  (c) Bub's Garage", null, 0);
        addBios("", null, 0);
        for (Check k : runChecks(bridgeStarting)) {
            addBios("  " + dots(k.label, 17) + " " + pad(fit(k.value, 18), 18), tagText(k.status), tagTok(k.status));
        }
        addBios("", null, 0);
        addBios("  Loading APRS2TAK...", null, 0);
        typed = 0;
        handler.postDelayed(bootTick, 70);
    }

    private void addBios(String text, String tag, int tok) {
        biosText.add(text);
        biosTag.add(tag);
        biosTagTok.add(tok);
    }

    private TermView.Row skipRow() {
        TermView.Row r = new TermView.Row();
        r.tap = col -> finishBoot();
        r.noPress();
        return r;
    }

    private final Runnable bootTick = new Runnable() {
        @Override
        public void run() {
            if (!booting) return;
            switch (bootPhase) {
                case 0: // logo wipes in, one row at a time
                    splashImg.reveal = Math.min(1f, splashImg.reveal + 1f / 13f);
                    body.invalidate();
                    if (splashImg.reveal < 1f) {
                        handler.postDelayed(this, 70);
                    } else {
                        bootPhase = 1;
                        handler.postDelayed(this, 1000);
                    }
                    break;
                case 1: // BIOS text types in
                    typed += 8;
                    int total = 0;
                    for (String t : biosText) total += t.length();
                    drawBios();
                    if (typed < total + 8) {
                        handler.postDelayed(this, 25);
                    } else {
                        bootPhase = 2;
                        handler.postDelayed(this, 900);
                    }
                    break;
                default:
                    finishBoot();
                    break;
            }
        }
    };

    private void drawBios() {
        List<TermView.Row> rows = new ArrayList<>();
        rows.add(skipRow());
        int left = typed;
        for (int i = 0; i < biosText.size(); i++) {
            String t = biosText.get(i);
            TermView.Row r = skipRow();
            if (left <= 0) {
                rows.add(r);
                continue;
            }
            int n = Math.min(t.length(), left);
            r.add(t.substring(0, n), SEC0);
            left -= t.length();
            if (left >= 0 && biosTag.get(i) != null) r.add(biosTag.get(i), biosTagTok.get(i));
            rows.add(r);
        }
        while (rows.size() < 24) rows.add(skipRow());
        body.setContent(rows, null);
    }

    private void finishBoot() {
        if (!booting) return;
        booting = false;
        handler.removeCallbacks(bootTick);
        screen = "main";
        stack.clear();
        render(true);
        announceUpdate();
    }

    /** The first time a new version runs, say so once at the bottom of the screen. */
    private void announceUpdate() {
        String now = versionName(), before = prefs.getString(KEY_RAN_VER, "");
        if (now.equals(before)) return;
        prefs.edit().putString(KEY_RAN_VER, now).apply();
        if (!before.isEmpty()) {
            if (UpdateCheck.isNewer(now, before)) showMessage("Updated to v" + now + " (from v" + before + ")", HOT);
            return;
        }
        // nothing saved yet (updating from 1.5.3 or older): Android knows if this install was an update
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi.lastUpdateTime > pi.firstInstallTime + 1000) showMessage("Updated to v" + now, HOT);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
    }

    // ================================================================ actions

    private void startBridge() {
        ContextCompat.startForegroundService(this, new Intent(this, BridgeService.class));
    }

    private void toggleBridge() {
        if (BridgeService.running) {
            stopService(new Intent(this, BridgeService.class));
            showMessage("Bridge stopped", DIM);
        } else {
            startBridge();
            showMessage("Bridge starting", HOT);
        }
        handler.postDelayed(() -> render(false), 400);
    }

    private void toggleCrt() {
        crt = !crt;
        prefs.edit().putBoolean(KEY_CRT, crt).apply();
        render(false);
    }

    // ---------------------------------------------------------------- share on mesh (multicast)

    private static final int REQ_LOCAL_NETWORK = 2;

    /** STATUS line for "Share on mesh". */
    private TermView.Row meshRow() {
        TermView.Row r = label("MESH");
        if (!MeshCast.enabled(this)) return r.add("[OFF]", DIM).add(" share: BRIDGE 4", SEC0, false);
        if (!MeshCast.permissionOk(this)) return r.add("[NO PERMISSION]", ALERT).add(" BRIDGE 4", SEC0, false);
        String ifc = MeshCast.findInterface(this);
        if (ifc == null) return r.add("[NO WI-FI]", ALERT).add(" join the mesh", SEC0, false);
        String err = MeshCast.error;
        if (err != null && !err.equals("no Wi-Fi")) return r.add("[ERROR]", ALERT).add(" " + fit(err, 20), SEC0, false);
        return r.add("[ON]", HOT).add(" " + ifc + " · " + MeshCast.sent + " sent", SEC0, false);
    }

    private void toggleMesh() {
        boolean on = !MeshCast.enabled(this);
        if (on && !MeshCast.permissionOk(this)) {
            // Android 17+: ask before using the local network; finish in onRequestPermissionsResult
            ActivityCompat.requestPermissions(this, new String[]{MeshCast.PERM_LOCAL_NETWORK}, REQ_LOCAL_NETWORK);
            return;
        }
        setMesh(on);
    }

    private void setMesh(boolean on) {
        prefs.edit().putBoolean(MeshCast.KEY_ON, on).apply();
        render(false);
        if (!on) {
            showMessage("Not sharing on the mesh", DIM);
        } else if (MeshCast.findInterface(this) == null) {
            showMessage("Sharing on, but no Wi-Fi: join the mesh's Wi-Fi", ALERT);
        } else {
            showMessage("Sharing stations to " + MeshCast.address(this) + " (Send test marker to try it)", HOT);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_LOCAL_NETWORK) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            setMesh(true);
        } else {
            showMessage("Share on mesh needs the Nearby devices permission (Android Settings, Apps, APRS2TAK)", ALERT);
        }
    }

    private void editMesh() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);
        int p = dp(8);
        box.setPadding(p, p, p, p);

        TermView top = new TermView(this, regular, bold);
        List<TermView.Row> tr = new ArrayList<>();
        tr.add(new TermView.Row().add("╭─ MESH ADDRESS " + rep('─', COLS - 17) + "╮", SEC0));
        String info = "Where Share on mesh sends each station. ATAK's SA multicast, " + MeshCast.DEFAULT_ADDR
                + ", reaches every ATAK on the network. TTL is how many network hops it may cross: 1 is "
                + "right for one network or a batman-adv mesh.";
        for (String w : wrap(info, COLS - 4)) {
            tr.add(new TermView.Row().add("│ ", SEC0).add(pad(w, COLS - 4), SEC0, false).add(" │", SEC0));
        }
        tr.add(new TermView.Row().add("╰" + rep('─', COLS - 2) + "╯", SEC0));
        top.setTheme(theme, false);
        top.setContent(tr, null);
        box.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final EditText addr = meshField(MeshCast.DEFAULT_ADDR, MeshCast.address(this), 21);
        final EditText ttl = meshField("TTL " + MeshCast.DEFAULT_TTL, String.valueOf(MeshCast.ttl(this)), 2);
        ttl.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), dp(10), dp(4), dp(4));
        box.addView(addr, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(dp(4), dp(4), dp(4), dp(10));
        box.addView(ttl, lp2);

        TermView buttons = new TermView(this, regular, bold);
        List<TermView.Row> br = new ArrayList<>();
        TermView.Row save = new TermView.Row().add(" ► ", HOT).add("[ SAVE ]", HOT);
        save.tap = c -> {
            String a = addr.getText().toString().trim();
            int t;
            try {
                t = Integer.parseInt(ttl.getText().toString().trim());
            } catch (NumberFormatException e) {
                t = -1;
            }
            if (!MeshCast.validAddress(a)) {
                showMessage("Use a multicast address and port, like " + MeshCast.DEFAULT_ADDR, ALERT);
                return;
            }
            if (t < 1 || t > 32) {
                showMessage("TTL must be 1 to 32", ALERT);
                return;
            }
            prefs.edit().putString(MeshCast.KEY_ADDR, a).putInt(MeshCast.KEY_TTL, t).apply();
            d.dismiss();
            render(false);
            showMessage("Mesh address " + a + ", TTL " + t, HOT);
        };
        TermView.Row def = new TermView.Row().add(" ► ", HOT).add("[ DEFAULT ]", SEC0);
        def.tap = c -> {
            addr.setText(MeshCast.DEFAULT_ADDR);
            ttl.setText(String.valueOf(MeshCast.DEFAULT_TTL));
        };
        TermView.Row cancel = new TermView.Row().add(" ► ", HOT).add("[ CANCEL ]", DIM);
        cancel.tap = c -> d.dismiss();
        br.add(save);
        br.add(def);
        br.add(cancel);
        buttons.setTheme(theme, false);
        buttons.setContent(br, null);
        box.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        d.show();
        addr.requestFocus();
    }

    private EditText meshField(String hint, String value, int maxLen) {
        EditText e = new EditText(this);
        e.setTypeface(bold);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        e.setTextColor(theme.color(HOT));
        e.setHintTextColor(theme.color(DIM));
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLen)});
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setStroke(dp(2), theme.color(SEC0));
        e.setBackground(bg);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setText(value);
        e.setSelection(e.getText().length());
        return e;
    }

    /** STATUS line for the local TAK server link. */
    private TermView.Row atakLinkRow(boolean run) {
        TermView.Row r = label("ATAK");
        if (!run) return r.add("[OFF]", DIM);
        if (LocalTak.clients() > 0) return r.add("[LINKED]", HOT).add(" server 18087", SEC0, false);
        if (LocalTak.error != null) return r.add("[ERROR]", ALERT).add(" port 18087 busy", SEC0, false);
        return r.add("[WAITING]", ALERT).add(" add server, Help 5", SEC0, false);
    }

    static String sourceName(String s) {
        switch (s) {
            case BridgeService.SRC_APRSDROID: return "APRSdroid";
            case BridgeService.SRC_POCKETPACKET: return "PocketPacket";
            default: return "Both";
        }
    }

    /** Both -> APRSdroid -> PocketPacket -> Both. */
    private void cycleSource() {
        String cur = BridgeService.source(this);
        String next = cur.equals(BridgeService.SRC_BOTH) ? BridgeService.SRC_APRSDROID
                : cur.equals(BridgeService.SRC_APRSDROID) ? BridgeService.SRC_POCKETPACKET : BridgeService.SRC_BOTH;
        prefs.edit().putString(KEY_SOURCE, next).apply();
        render(false);
        showMessage(next.equals(BridgeService.SRC_BOTH) ? "Listening to APRSdroid and PocketPacket"
                : "Listening to " + sourceName(next) + " only", HOT);
    }

    private void openPocketPacket() {
        Intent i = getPackageManager().getLaunchIntentForPackage(POCKETPACKET_PKG);
        if (i != null) startActivity(i);
        else openUrl("https://github.com/BubsGarage");
    }

    private void toggleAuto() {
        boolean a = !prefs.getBoolean(KEY_AUTOSTART, true);
        prefs.edit().putBoolean(KEY_AUTOSTART, a).apply();
        render(false);
        showMessage(a ? "Bridge starts when the app opens" : "Start the bridge yourself (B 1)", HOT);
    }

    private void sendTestMarker() {
        double lat, lon;
        String near;
        Location own = BridgeService.ownLocation;
        BridgeService.Station newest = BridgeService.newestWithPosition();
        if (own != null) {
            lat = own.getLatitude();
            lon = own.getLongitude();
            near = "you";
        } else if (newest != null) {
            lat = newest.lat;
            lon = newest.lon;
            near = newest.call;
        } else {
            showMessage("No position yet. Start APRSdroid or PocketPacket and let it hear a station or send a beacon.", ALERT);
            return;
        }
        Location loc = new Location("aprs2tak");
        loc.setLatitude(lat + 0.0009);   // about 100 m north
        loc.setLongitude(lon);
        String xml = Cot.build("APRS2TAK.TEST", "APRS2TAK TEST",
                "APRS2TAK test marker. A real APRS symbol (a person) means the iconset works. "
                        + "A yellow clover means: import the APRS iconset (Help 2).",
                loc, new char[]{'/', '['}, 10);
        final String where = near;
        final boolean mesh = MeshCast.send(this, "APRS2TAK.TEST", xml, loc.getLatitude(), loc.getLongitude(), true);
        Cot.send(xml, ok -> handler.post(() -> {
            if (LocalTak.clients() > 0) {
                showMessage("Test sent ~100 m north of " + where + (mesh ? ", and to the mesh" : "")
                        + ". Look in ATAK.", HOT);
            } else if (ok) {
                showMessage("Sent to ATAK's 4242 input only. That needs Wi-Fi: add the APRS2TAK "
                        + "server in ATAK (Help 5) to work without it.", ALERT);
            } else {
                showMessage("Could not send the test marker.", ALERT);
            }
        }));
    }

    private void editCallsign() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);
        int p = dp(8);
        box.setPadding(p, p, p, p);

        TermView top = new TermView(this, regular, bold);
        List<TermView.Row> tr = new ArrayList<>();
        tr.add(new TermView.Row().add("╭─ MY CALLSIGN " + rep('─', COLS - 16) + "╮", SEC0));
        String info = "Optional. Enter the exact callsign and SSID APRSdroid beacons as, for example "
                + "N0CALL-7. That one station is kept off the map, since ATAK already shows you. "
                + "Your other stations still show. Leave blank to show everything.";
        for (String w : wrap(info, COLS - 4)) {
            tr.add(new TermView.Row().add("│ ", SEC0).add(pad(w, COLS - 4), SEC0, false).add(" │", SEC0));
        }
        tr.add(new TermView.Row().add("╰" + rep('─', COLS - 2) + "╯", SEC0));
        top.setTheme(theme, false);
        top.setContent(tr, null);
        box.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final EditText edit = new EditText(this);
        edit.setTypeface(bold);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        edit.setTextColor(theme.color(HOT));
        edit.setHintTextColor(theme.color(DIM));
        edit.setHint("N0CALL-7");
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(9)});
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.BLACK);
        bg.setStroke(dp(2), theme.color(SEC0));
        edit.setBackground(bg);
        edit.setPadding(dp(12), dp(10), dp(12), dp(10));
        edit.setText(prefs.getString(KEY_CALL, ""));
        edit.setSelection(edit.getText().length());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), dp(10), dp(4), dp(10));
        box.addView(edit, lp);

        TermView buttons = new TermView(this, regular, bold);
        List<TermView.Row> br = new ArrayList<>();
        TermView.Row save = new TermView.Row().add(" ► ", HOT).add("[ SAVE ]", HOT);
        save.tap = c -> {
            String v = edit.getText().toString().trim().toUpperCase(Locale.US);
            if (!v.isEmpty() && !v.matches("[A-Z0-9]{1,6}(-[0-9]{1,2})?")) {
                showMessage("Use a callsign like N0CALL or N0CALL-7", ALERT);
                return;
            }
            prefs.edit().putString(KEY_CALL, v).apply();
            d.dismiss();
            render(false);
            showMessage(v.isEmpty() ? "Showing every station" : "Hiding " + v + " from the map", HOT);
        };
        TermView.Row clear = new TermView.Row().add(" ► ", HOT).add("[ CLEAR ]", SEC0);
        clear.tap = c -> edit.setText("");
        TermView.Row cancel = new TermView.Row().add(" ► ", HOT).add("[ CANCEL ]", DIM);
        cancel.tap = c -> d.dismiss();
        br.add(save);
        br.add(clear);
        br.add(cancel);
        buttons.setTheme(theme, false);
        buttons.setContent(br, null);
        box.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        d.show();
        edit.requestFocus();
    }

    private boolean batteryOk() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    @SuppressWarnings("BatteryLife")
    private void fixBattery() {
        if (batteryOk()) {
            showMessage("Already unrestricted. Check your APRS app too (Help 6).", HOT);
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e2) {
                showMessage("Open Android Settings, Apps, APRS2TAK, Battery", ALERT);
            }
        }
    }

    private void fixNotifications() {
        if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            showMessage("Notifications are already allowed", HOT);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            showMessage("Open Android Settings, Apps, APRS2TAK, Notifications", ALERT);
        }
    }

    private boolean installed(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private String atakPkg() {
        for (String p : ATAK_PKGS) if (installed(p)) return p;
        return null;
    }

    private void openAprsdroid() {
        Intent i = getPackageManager().getLaunchIntentForPackage(APRSDROID_PKG);
        if (i != null) startActivity(i);
        else openUrl("https://aprsdroid.org/");
    }

    private void openAtak() {
        String p = atakPkg();
        Intent i = p == null ? null : getPackageManager().getLaunchIntentForPackage(p);
        if (i != null) startActivity(i);
        else showMessage("ATAK not found. Install ATAK-CIV from the Play Store.", ALERT);
    }

    // ================================================================ updates

    /** Newest version on GitHub if it's newer than this one, else "". */
    private String updateVersion() {
        String v = prefs.getString(KEY_UPD_VER, "");
        return !v.isEmpty() && UpdateCheck.isNewer(v, versionName()) ? v : "";
    }

    /** Asks GitHub in the background. Manual checks report every result; daily ones stay quiet unless there's news. */
    private void checkForUpdates(boolean manual) {
        if (updChecking) return;
        updChecking = true;
        prefs.edit().putLong(KEY_UPD_TRY, System.currentTimeMillis()).apply();
        if (manual) { showMessage("Checking GitHub for updates…", HOT); render(false); }
        final String ua = "APRS2TAK/" + versionName() + " (Android)";
        new Thread(() -> {
            UpdateCheck.Release r = null;
            String err = null;
            try {
                r = UpdateCheck.fetchLatest(REPO, ua);
            } catch (Exception e) {
                err = e.getMessage() == null ? "no internet?" : e.getMessage();
            }
            final UpdateCheck.Release rel = r;
            final String error = err;
            runOnUiThread(() -> {
                updChecking = false;
                if (isFinishing() || isDestroyed()) return;
                if (rel != null) {
                    boolean wasNew = !updateVersion().equals(rel.version) || updateVersion().isEmpty();
                    prefs.edit().putLong(KEY_UPD_LAST, System.currentTimeMillis())
                            .putString(KEY_UPD_VER, rel.version).putString(KEY_UPD_APK, rel.apkUrl)
                            .putString(KEY_UPD_PAGE, rel.page).putString(KEY_UPD_NOTES, rel.notes).apply();
                    if (!updateVersion().isEmpty()) {
                        if (manual || wasNew) showMessage("APRS2TAK v" + rel.version + " is out: CONFIG 8", ALERT);
                        if (manual && !screen.equals("update")) { go("update"); return; }
                    } else if (manual) {
                        showMessage("You're up to date (v" + versionName() + ")", HOT);
                    }
                } else if (manual) {
                    showMessage("Couldn't check: " + error, ALERT);
                }
                if (!booting) render(false);
            });
        }, "update-check").start();
    }

    private TermView.Row updButton(String label, int tok, Runnable action) {
        TermView.Row r = new TermView.Row().add(" ► ", HOT).add("[ " + fit(label, W - 8) + " ]", tok);
        r.tap = c -> action.run();
        r.pressTok = SEC0;
        return r;
    }

    /** Download / progress / install rows for the update page. */
    private void addDownloadRows(List<TermView.Row> c, String v, String apk) {
        boolean same = v.equals(dlVer);
        if (dlState == DL_RUNNING && same) {
            int pct = dlTotal > 0 ? (int) Math.min(100, dlDone * 100 / dlTotal) : -1;
            c.add(new TermView.Row().add("Downloading v" + v + "  ", SEC0)
                    .add(pct >= 0 ? pct + "%" : UpdateDownload.size(dlDone), HOT, true).noPress());
            int bw = W - 2, fill = pct >= 0 ? pct * bw / 100 : 0;
            c.add(new TermView.Row().add(rep('█', fill), HOT).add(rep('─', bw - fill), DIM).noPress());
            if (dlTotal > 0) c.add(new TermView.Row()
                    .add(UpdateDownload.size(dlDone) + " of " + UpdateDownload.size(dlTotal), SUB).noPress());
            c.add(new TermView.Row().noPress());
            c.add(updButton("Cancel download", DIM, () -> {
                if (dlCancel != null) dlCancel.set(true);
            }));
        } else if (dlState == DL_READY && same) {
            c.add(updButton("Install v" + v, HOT, this::installUpdate));
        } else {
            boolean failed = dlState == DL_FAILED && same;
            if (failed) {
                addWrapped(c, "Download failed: " + dlError, "! ", ALERT, ALERT, true);
                c.add(new TermView.Row());
            }
            c.add(updButton((failed ? "Try again: " : "") + "Download & install v" + v, HOT,
                    () -> startUpdateDownload(v, apk)));
            if (failed) c.add(updButton("Download in the browser instead", SEC0, () -> {
                showMessage("When it's downloaded, open it and tap Update", HOT);
                openUrl(apk);
            }));
        }
    }

    private File updateDir() {
        return new File(getCacheDir(), "updates");
    }

    private void clearUpdateFiles() {
        File[] old = updateDir().listFiles();
        if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    /** Downloads the update APK into the app's own storage, then opens Android's installer. */
    private void startUpdateDownload(String ver, String url) {
        if (dlState == DL_RUNNING) return;
        clearUpdateFiles();
        File dir = updateDir();
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        final File dest = new File(dir, "APRS2TAK-" + ver + ".apk");
        final AtomicBoolean cancel = new AtomicBoolean(false);
        dlVer = ver;
        dlDone = 0;
        dlTotal = -1;
        dlError = "";
        dlFile = dest;
        dlCancel = cancel;
        dlState = DL_RUNNING;
        showMessage("Downloading APRS2TAK v" + ver + "…", HOT);
        render(false);
        final String ua = "APRS2TAK/" + versionName() + " (Android)";
        new Thread(() -> {
            String err = null;
            try {
                UpdateDownload.download(url, dest, ua, (done, total) -> runOnUiThread(() -> {
                    if (dlCancel != cancel) return;
                    dlDone = done;
                    dlTotal = total;
                    long now = System.currentTimeMillis();
                    if (screen.equals("update") && now - dlLastDraw > 250) {
                        dlLastDraw = now;
                        render(false);
                    }
                }), cancel);
                err = checkApk(dest);
            } catch (Exception e) {      // anything at all: never leave the page stuck on "Downloading"
                err = e.getMessage() == null ? "no internet?" : e.getMessage();
            }
            final String error = err;
            runOnUiThread(() -> {
                if (dlCancel != cancel) return;
                if (cancel.get()) {
                    dlState = DL_IDLE;
                    //noinspection ResultOfMethodCallIgnored
                    dest.delete();
                    showMessage("Download cancelled", DIM);
                } else if (error != null) {
                    dlState = DL_FAILED;
                    dlError = error;
                    //noinspection ResultOfMethodCallIgnored
                    dest.delete();
                    showMessage("Update download failed", ALERT);
                } else {
                    dlState = DL_READY;
                    installUpdate();
                }
                if (!isFinishing() && !booting) render(false);
            });
        }, "update-download").start();
    }

    /** Makes sure the download really is a newer APRS2TAK before offering it. Returns a problem, or null. */
    private String checkApk(File f) {
        PackageInfo pi = getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        if (pi == null) return "the file isn't a working app";
        if (!getPackageName().equals(pi.packageName)) return "the file isn't APRS2TAK";
        String v = pi.versionName == null ? "" : pi.versionName;
        if (!UpdateCheck.isNewer(v, versionName())) return "the file (v" + v + ") isn't newer than this one";
        return null;
    }

    /** Hands the downloaded APK to Android's installer, asking for install permission first if needed. */
    private void installUpdate() {
        if (dlFile == null || !dlFile.exists()) {
            dlState = DL_IDLE;
            showMessage("The download is gone. Download it again.", ALERT);
            render(false);
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            installPending = true;
            showMessage("Turn on Allow from this source, then come back", ALERT);
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                showMessage("Allow APRS2TAK to install apps in Android Settings", ALERT);
            }
            return;
        }
        installPending = false;
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", dlFile);
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            showMessage("Tap Update to install v" + dlVer, HOT);
            startActivity(i);
        } catch (Exception e) {
            dlState = DL_FAILED;
            dlError = "couldn't open Android's installer";
            render(false);
        }
    }

    private void buildUpdate(List<TermView.Row> rows, List<TermView.Img> imgs) {
        String v = updateVersion();
        pageHeader(rows, imgs, "UPDATE", v.isEmpty() ? "You have the newest version"
                : "v" + v + " is out · you have v" + versionName());
        List<TermView.Row> c = new ArrayList<>();
        c.add(new TermView.Row());
        if (v.isEmpty()) {
            c.add(new TermView.Row().add("APRS2TAK v" + versionName() + " is the latest release.", SEC0));
            c.add(new TermView.Row());
            c.add(updButton("Check again", HOT, () -> checkForUpdates(true)));
        } else {
            final String apk = prefs.getString(KEY_UPD_APK, ""), page = prefs.getString(KEY_UPD_PAGE, "");
            if (!apk.isEmpty()) addDownloadRows(c, v, apk);
            c.add(updButton("Release page on GitHub", SEC0, () -> openUrl(page.isEmpty() ? GITHUB_RELEASES : page)));
            final String ver = v;
            c.add(updButton("Not now", DIM, () -> {
                prefs.edit().putString(KEY_UPD_SKIP, ver).apply();
                getOnBackPressedDispatcher().onBackPressed();
            }));
            c.add(new TermView.Row());
            addWrapped(c, "Your settings stay put: the new version installs over this one.", "· ", HOT, SUB, false);
            addWrapped(c, "The first time, Android asks you to allow APRS2TAK to install apps. Turn on "
                    + "Allow from this source, then come back.", "· ", HOT, SUB, false);
            String notes = prefs.getString(KEY_UPD_NOTES, "");
            if (!notes.isEmpty()) {
                c.add(new TermView.Row());
                c.add(new TermView.Row().add("WHAT'S NEW", HOT, true));
                for (String l : notes.split("\\n")) {
                    l = l.replace("**", "").replace("`", "").trim();
                    if (l.isEmpty()) continue;
                    if (l.startsWith("#")) c.add(new TermView.Row().add(fit(l.replaceAll("^#+\\s*", ""), W), SUB, true));
                    else if (l.startsWith("- ") || l.startsWith("* ")) addWrapped(c, l.substring(2), "· ", HOT, SEC0, false);
                    else for (String w : wrap(l, W)) c.add(new TermView.Row().add(w, SEC0));
                }
            }
        }
        c.add(new TermView.Row());
        for (TermView.Row r : c) if (r.tap == null) r.noPress();
        frame(rows, c);
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            showMessage(url, HOT);
        }
    }

    // ================================================================ small helpers

    private String cachedVersion;

    /** This app's version; looked up once (the screen asks every second). */
    private String versionName() {
        if (cachedVersion != null) return cachedVersion;
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            cachedVersion = v == null ? "?" : v;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
        return cachedVersion;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private static String utcClock() {
        SimpleDateFormat f = new SimpleDateFormat("'UTC' HH:mm:ss  EEE MMM dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date()).toUpperCase(Locale.US);
    }

    private static String localClock() {
        return new SimpleDateFormat("h:mm a z", Locale.US).format(new Date());
    }

    private static String hms(long t) {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(t));
    }

    private static String ago(long t) {
        long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        if (s < 60) return s + "s ago";
        if (s < 3600) return (s / 60) + "m ago";
        return (s / 3600) + "h " + ((s % 3600) / 60) + "m ago";
    }

    static String staleShort(int m) {
        return m < 120 ? m + "m" : (m / 60) + "h";
    }

    static String staleLong(int m) {
        return m < 120 ? m + " min" : (m / 60) + " hours";
    }

    private static String spaces(int n) {
        return rep(' ', n);
    }

    private static String rep(char c, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }

    private static String fit(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n);
    }

    private static String pad(String s, int n) {
        StringBuilder sb = new StringBuilder(fit(s, n));
        while (sb.length() < n) sb.append(' ');
        return sb.toString();
    }

    private static TermView.Row indent(int n) {
        return new TermView.Row().add(spaces(n), SEC0);
    }

    private static TermView.Row center(String text, int tok, boolean bold) {
        String t = fit(text, COLS);
        return new TermView.Row().add(spaces(Math.max(0, (COLS - t.length()) / 2)), tok).add(t, tok, bold);
    }

    private static TermView.Row label(String name) {
        return new TermView.Row().add(pad(name, 10), SEC0);
    }

    /** Rounded STATUS-style panel without a section letter. */
    private static void panel(List<TermView.Row> rows, String title, int sec, List<TermView.Row> content) {
        rows.add(new TermView.Row().add("╭─ " + title + " " + rep('─', COLS - title.length() - 5) + "╮", sec));
        for (TermView.Row c : content) {
            TermView.Row r = new TermView.Row().add("│ ", sec);
            r.spans.addAll(c.spans);
            r.add(spaces(Math.max(0, COLS - 3 - c.length())), sec).add("│", sec);
            r.noPress();
            rows.add(r);
        }
        rows.add(new TermView.Row().add("╰" + rep('─', COLS - 2) + "╯", sec));
    }

    /** Rounded menu section: ╭─ [B] BRIDGE ───╮ with item rows. */
    private static void section(List<TermView.Row> rows, int sec, char letter, String title,
                                List<TermView.Row> items) {
        String head = "╭─ [" + letter + "] " + title + " ";
        rows.add(new TermView.Row().add("╭─ [", sec).add(String.valueOf(letter), HOT)
                .add("] " + title + " " + rep('─', COLS - head.length() - 1) + "╮", sec));
        rows.addAll(items);
        rows.add(new TermView.Row().add("╰" + rep('─', COLS - 2) + "╯", sec));
    }

    /** "│   [n] Name ........ TAG │" — tag right-aligned, whole row inverse while pressed. */
    private static TermView.Row item(int sec, int n, String name, int nameTok, String tag, int tagTok,
                                     TermView.Tap tap) {
        int inner = COLS - 2;
        String right = (tag == null || tag.isEmpty()) ? " " : " " + tag + " ";
        String nm = "] " + name;
        int used = 4 + 1 + nm.length() + right.length();
        TermView.Row r = new TermView.Row().add("│", sec)
                .add("   [", nameTok, false)
                .add(String.valueOf(n), HOT)
                .add(nm + spaces(Math.max(0, inner - used)), nameTok, false)
                .add(right, tagTok)
                .add("│", sec);
        r.tap = tap;
        r.pressFrom = 1;
        r.pressTo = COLS - 1;
        r.pressTok = sec;
        return r;
    }

    static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            while (word.length() > width) {           // hard-break very long words
                if (line.length() > 0) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                out.add(word.substring(0, width));
                word = word.substring(width);
            }
            if (line.length() == 0) line.append(word);
            else if (line.length() + 1 + word.length() <= width) line.append(' ').append(word);
            else {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (line.length() > 0 || out.isEmpty()) out.add(line.toString());
        return out;
    }
}
