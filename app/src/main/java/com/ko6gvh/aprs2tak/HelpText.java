package com.ko6gvh.aprs2tak;

/**
 * In-app help pages. Simple markup, rendered by MainActivity:
 *   "# TITLE"         section heading
 *   "- text"          bullet
 *   "1. text"         numbered step
 *   "> text"          tip (highlight colour)
 *   "! text"          warning (alert colour)
 *   "@action|Label"   tappable button row (actions handled in MainActivity)
 *   ""                blank line
 *   anything else     paragraph
 */
final class HelpText {

    static final String[] IDS = {"quick", "iconset", "aprsdroid", "atak", "battery", "trouble", "check", "about"};
    static final String[] MENU = {"Quick start", "APRS symbols (iconset)", "APRSdroid setup", "ATAK setup",
            "Battery & background", "Troubleshooting", "System check", "About"};

    static String title(String id) {
        switch (id) {
            case "quick": return "QUICK START";
            case "iconset": return "APRS SYMBOLS";
            case "aprsdroid": return "APRSDROID SETUP";
            case "atak": return "ATAK SETUP";
            case "battery": return "BATTERY";
            case "trouble": return "TROUBLESHOOT";
            case "about": return "ABOUT";
            default: return "HELP";
        }
    }

    static String desc(String id) {
        switch (id) {
            case "quick": return "From zero to stations on the map";
            case "iconset": return "Real APRS symbols in ATAK";
            case "aprsdroid": return "Get APRSdroid hearing stations";
            case "atak": return "How stations reach the map";
            case "battery": return "Keep the bridge running";
            case "trouble": return "Fixes, by symptom";
            case "about": return "Hamer Radio Labs";
            default: return "";
        }
    }

    static String[] page(String id) {
        switch (id) {
            case "quick": return QUICK;
            case "iconset": return ICONSET;
            case "aprsdroid": return APRSDROID;
            case "atak": return ATAK;
            case "battery": return BATTERY;
            case "trouble": return TROUBLE;
            case "about": return ABOUT;
            default: return new String[]{"Page not found."};
        }
    }

    private static final String[] QUICK = {
            "APRS2TAK puts the APRS stations that APRSdroid hears onto your ATAK map, "
                    + "with their real APRS symbols. Everything runs on this phone: no internet, "
                    + "no TAK server, no laptop and no ATAK plugin.",
            "",
            "# WHAT YOU NEED",
            "- ATAK-CIV (Play Store or tak.gov)",
            "- APRSdroid, set up and receiving APRS from a radio (DigiRig or audio cable, "
                    + "Bluetooth TNC) or from APRS-IS over the internet",
            "- The APRS iconset file aprs-iconset.zip from the APRS2TAK GitHub release page",
            "",
            "# SETUP, ONE TIME",
            "1. Import the APRS iconset into ATAK. See Help 2.",
            "2. Allow notifications for APRS2TAK when asked. The bridge shows a small "
                    + "notification while it runs.",
            "3. Set APRS2TAK and APRSdroid to Unrestricted battery. See Help 5.",
            "4. Optional: enter your callsign and SSID under CONFIG to hide your own beacon.",
            "",
            "# EVERY TIME",
            "1. Open APRS2TAK. The bridge starts by itself (CONFIG 5 turns that off).",
            "2. Start APRSdroid as you normally do.",
            "3. Open ATAK. Stations appear as APRSdroid hears them.",
            "",
            "> First time? Tap Send test marker. A test station appears in ATAK about "
                    + "100 m north of you. If it shows a real APRS symbol, everything works.",
            "",
            "@test|Send test marker",
            "@check|Run system check",
    };

    private static final String[] ICONSET = {
            "ATAK only knows military-style markers. To show APRS symbols (cars, houses, "
                    + "digipeaters, weather stations and so on), ATAK needs the APRS iconset. "
                    + "You import it once.",
            "",
            "# IMPORT THE ICONSET",
            "1. On this phone, open the APRS2TAK GitHub release page and download "
                    + "aprs-iconset.zip. It lands in the Download folder.",
            "2. In ATAK, tap the menu (three lines), then Import, then Local SD.",
            "3. Open the Download folder and tap aprs-iconset.zip.",
            "4. Fully close ATAK (swipe it away in recent apps) and open it again.",
            "",
            "# CHECK IT WORKED",
            "- In ATAK, open Point Dropper and open the iconset list. An iconset named "
                    + "APRS should be there.",
            "- Or tap Send test marker below. A real APRS symbol means the iconset works.",
            "",
            "@test|Send test marker",
            "@release|Open the GitHub release page",
            "",
            "# OVERLAYS",
            "Some symbols carry a letter or number, like a LoRa iGate (L on a diamond) or a "
                    + "fill-in digi (1 on a star). Common overlay symbols show their character. "
                    + "Rare ones show the plain symbol. The full symbol code is always in the "
                    + "marker's remarks, for example [symbol L&].",
            "",
            "# IF IT SHOWS THE WRONG NAME",
            "If Point Dropper lists the iconset as aprs-iconset instead of APRS, ATAK "
                    + "imported an old or changed file. Delete it there and import the zip from "
                    + "the latest release again.",
            "",
            "! Old markers keep their old look. After importing, delete the APRS markers in "
                    + "ATAK (Overlay Manager) or wait for each station's next beacon.",
    };

    private static final String[] APRSDROID = {
            "APRSdroid does the radio work: it decodes APRS packets and tells other apps "
                    + "about every position it hears. APRS2TAK listens for those messages.",
            "",
            "# INSTALL",
            "- APRSdroid is on Google Play and on aprsdroid.org.",
            "@aprsdroid|Open APRSdroid",
            "",
            "# CONNECTION",
            "In APRSdroid's preferences, set the connection to match your gear. Menu names "
                    + "can differ a little between versions:",
            "- DigiRig or audio cable: Audio (AFSK). Pick Digirig if your version lists it.",
            "- Bluetooth TNC (Mobilinkd, radios with a built-in TNC): TNC (KISS) over Bluetooth.",
            "- No radio: APRS-IS over the internet also works. Stations from the internet go "
                    + "to ATAK the same way.",
            "",
            "# CHECK IT IS HEARING STATIONS",
            "1. Start tracking in APRSdroid.",
            "2. Open APRSdroid's Log screen. Lines marked Received mean it is decoding packets.",
            "3. Here, STATUS SENT should go up as stations arrive.",
            "",
            "> If APRSdroid's log shows nothing received, the problem is on the radio side: "
                    + "frequency (144.390 MHz in North America), volume or audio levels, squelch, "
                    + "or antenna. APRS2TAK can only show what APRSdroid decodes.",
            "",
            "# YOUR OWN BEACON",
            "APRSdroid also reports your own beacons. Put the exact callsign and SSID that "
                    + "APRSdroid uses (for example N0CALL-7) in CONFIG 1 to keep it off the map, "
                    + "since ATAK already shows your position.",
    };

    private static final String[] ATAK = {
            "APRS2TAK sends each station to ATAK as a normal map marker, over the phone's "
                    + "internal network (127.0.0.1, UDP port 4242). Nothing leaves the phone.",
            "",
            "# THE ATAK INPUT",
            "ATAK listens on port 4242 by default. To check:",
            "1. ATAK menu, Settings, Network Preferences, Network Connection Preferences, "
                    + "Manage Inputs.",
            "2. The input named Default, 0.0.0.0:4242:udp, must be there and checked.",
            "3. If it is missing, add a UDP input on port 4242.",
            "",
            "@atak|Open ATAK",
            "",
            "# THE MARKERS",
            "- Each station is one marker, named with its callsign. New beacons move it.",
            "- Tap a marker to see its remarks: the symbol code and the raw APRS packet.",
            "- Markers disappear after the KEEP time (CONFIG 2) with no new beacon.",
            "- To find one station: Overlay Manager (the layers icon), then search.",
            "- Markers normally stay on this phone. They are not part of your TAK team.",
            "",
            "# NO PLUGIN NEEDED",
            "APRS2TAK is a separate app, not an ATAK plugin. It works with the Play Store "
                    + "ATAK and next to any plugins you already use.",
    };

    private static final String[] BATTERY = {
            "Android pauses apps in the background to save battery. If it pauses APRS2TAK or "
                    + "APRSdroid, stations stop reaching ATAK until you open the app again.",
            "",
            "# SET BOTH APPS TO UNRESTRICTED",
            "1. Tap the button below and allow APRS2TAK to run in the background.",
            "2. For APRSdroid: Android Settings, Apps, APRSdroid, Battery (or App battery "
                    + "usage), then Unrestricted.",
            "",
            "@battery|Allow APRS2TAK in background",
            "",
            "# PHONE MAKERS",
            "- Motorola, Pixel: App battery usage, Unrestricted.",
            "- Samsung: also check Battery, Background usage limits, and make sure neither "
                    + "app is in Sleeping or Deep sleeping apps.",
            "- Others: look for battery optimisation or auto-start settings for both apps.",
            "",
            "# THE NOTIFICATION",
            "While the bridge runs, Android shows an APRS2TAK running notification. That is "
                    + "what keeps it alive. Leave notifications allowed.",
            "",
            "@notif|Allow notifications",
    };

    private static final String[] TROUBLE = {
            "Start with the system check. It tests everything this app can see.",
            "@check|Run system check",
            "@test|Send test marker",
            "",
            "# NO STATIONS AT ALL",
            "Follow the chain, one link at a time:",
            "1. APRSdroid's Log shows Received lines? If not, see Help 3: it is a radio problem.",
            "2. STATUS SENT goes up here? If not, check the bridge is RUNNING and APRSdroid is "
                    + "really running (not paused by battery saving).",
            "3. Send test marker shows in ATAK? If not, check ATAK's Default 4242 input (Help 4) "
                    + "and that ATAK is open.",
            "",
            "# SENT GOES UP, BUT NOTHING IN ATAK",
            "- Check ATAK's Default input, 0.0.0.0:4242:udp, is checked (Help 4).",
            "- Close ATAK completely and open it again.",
            "- Send a test marker and look about 100 m north of your position.",
            "",
            "# YELLOW CLOVERS OR GREEN SQUARES",
            "ATAK got the station but not its APRS symbol.",
            "- The iconset is not imported, or an old copy is. Re-import aprs-iconset.zip "
                    + "from the latest release (Help 2) and restart ATAK.",
            "- Delete the old markers so they come back with symbols.",
            "",
            "# ONE STATION IS MISSING",
            "- Is it in Recent stations here? If not, APRSdroid never reported it.",
            "- Status reports, messages and telemetry have no position, so they make no marker.",
            "- It may be hidden as your own callsign. CONFIG 1 hides only the exact "
                    + "callsign+SSID shown there.",
            "- At home, your home station may sit right under your own position arrow. Search "
                    + "for it in ATAK's Overlay Manager.",
            "- It may have gone stale. Raise KEEP (CONFIG 2).",
            "",
            "# STATIONS LEAVE TOO SOON OR TOO LATE",
            "Change KEEP (CONFIG 2). Each station picks up the new time on its next beacon.",
            "",
            "# THE BRIDGE STOPS IN THE BACKGROUND",
            "- Set APRS2TAK and APRSdroid to Unrestricted battery (Help 5).",
            "- Keep notifications allowed for APRS2TAK.",
            "",
            "# WRONG SYMBOL, OR NO OVERLAY LETTER",
            "Rare overlays show the plain symbol. If a common symbol looks wrong, note the "
                    + "station and its [symbol ..] code from the marker's remarks and report it.",
            "",
            "# AFTER UPDATING APRS2TAK",
            "Your settings carry over. If the release notes say the iconset changed, import "
                    + "the new aprs-iconset.zip too.",
            "",
            "# REPORTING A PROBLEM",
            "Open an issue on the APRS2TAK GitHub page with: phone model and Android version, "
                    + "ATAK and APRSdroid versions, a screenshot of the system check, and the "
                    + "APRSdroid log line for the station.",
            "@github|Open the GitHub page",
    };

    private static final String[] ABOUT = {
            "APRS2TAK shows APRS stations heard by APRSdroid on the ATAK map, with real APRS "
                    + "symbols. No plugin, no internet, no server.",
            "",
            "# HAMER RADIO LABS",
            "A Hamer Radio Labs project, from Bub's Garage.",
            "@github|github.com/BubsGarage/APRS2TAK",
            "",
            "# LICENSE",
            "Free and open source under the MIT license.",
            "",
            "# CREDITS",
            "- APRS symbols: the aprs.fi symbol set by OH7LZB, github.com/hessu/aprs-symbols",
            "- APRSdroid inter-app API: aprsdroid.org/api",
            "- Font: DejaVu Sans Mono (Bitstream Vera license, DejaVu changes public domain)",
            "",
            "Not affiliated with the TAK Product Center, APRSdroid or aprs.fi.",
    };
}
