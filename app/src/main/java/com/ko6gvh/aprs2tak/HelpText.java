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

    static final String[] IDS = {"quick", "iconset", "aprsdroid", "pocketpacket", "atak", "battery", "trouble", "check", "about"};
    static final String[] MENU = {"Quick start", "APRS symbols (iconset)", "APRSdroid setup", "PocketPacket setup", "ATAK setup",
            "Battery & background", "Troubleshooting", "System check", "About"};

    static String title(String id) {
        switch (id) {
            case "quick": return "QUICK START";
            case "iconset": return "APRS SYMBOLS";
            case "aprsdroid": return "APRSDROID SETUP";
            case "pocketpacket": return "POCKETPACKET";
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
            case "pocketpacket": return "The phone as the TNC, no APRSdroid";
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
            case "pocketpacket": return POCKETPACKET;
            case "atak": return ATAK;
            case "battery": return BATTERY;
            case "trouble": return TROUBLE;
            case "about": return ABOUT;
            default: return new String[]{"Page not found."};
        }
    }

    private static final String[] QUICK = {
            "APRS2TAK puts the APRS stations that APRSdroid or PocketPacket hears onto your ATAK map, "
                    + "with their real APRS symbols. Everything runs on this phone: no internet, "
                    + "no outside TAK server, no laptop and no ATAK plugin.",
            "",
            "# WHAT YOU NEED",
            "- ATAK-CIV (Play Store or tak.gov)",
            "- An APRS app: APRSdroid (radio or APRS-IS over the internet), or PocketPacket "
                    + "in APRS mode (radio through a DigiRig or Bluetooth TNC). See Help 3 and 4.",
            "- The APRS iconset file aprs-iconset.zip from the APRS2TAK GitHub release page",
            "",
            "# SETUP, ONE TIME",
            "1. Import the APRS iconset into ATAK. See Help 2.",
            "2. Add the APRS2TAK server in ATAK (127.0.0.1, TCP, port 18087). See Help 5. "
                    + "This is what makes it work with Wi-Fi and data off.",
            "3. Allow notifications for APRS2TAK when asked. The bridge shows a small "
                    + "notification while it runs.",
            "4. Set APRS2TAK and your APRS app to Unrestricted battery. See Help 6.",
            "5. Optional: enter your callsign and SSID under CONFIG to hide your own beacon.",
            "",
            "# EVERY TIME",
            "1. Open APRS2TAK. The bridge starts by itself (CONFIG 5 turns that off).",
            "2. Start APRSdroid, or PocketPacket in APRS mode, as you normally do.",
            "3. Open ATAK. Stations appear as they're heard.",
            "",
            "> CONFIG 7 (APRS source) picks which app APRS2TAK listens to: APRSdroid, "
                    + "PocketPacket, or Both (the default).",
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

    private static final String[] POCKETPACKET = {
            "PocketPacket is a Hamer Radio Labs app that does the radio work itself: its "
                    + "built-in modem decodes APRS straight from a DigiRig (or a Bluetooth KISS TNC). "
                    + "It shares every position it hears the same way APRSdroid does, so you don't "
                    + "need APRSdroid at all.",
            "@pocketpacket|Open PocketPacket",
            "",
            "# SETUP",
            "1. In PocketPacket, tap MODE on the main screen to switch to APRS.",
            "2. Tune the radio to 144.390 MHz. Squelch 0, VOX off.",
            "3. In PocketPacket's APRS section, check Share with APRS2TAK is ON.",
            "4. Start PocketPacket's monitor (MONITOR 1).",
            "5. Here, set CONFIG 7 (APRS source) to PocketPacket or Both.",
            "",
            "# CHECK IT WORKS",
            "- PocketPacket's APRS 1 (Stations heard) fills up as stations are decoded.",
            "- The system check here shows PocketPkt data with a time once one arrives.",
            "- Marker remarks in ATAK say APRS via PocketPacket.",
            "",
            "> Don't run APRSdroid and PocketPacket on the radio at the same time. Only one "
                    + "app can have the DigiRig's audio.",
            "",
            "# YOUR OWN BEACON",
            "PocketPacket tells APRS2TAK its APRS call when the monitor starts, so your own "
                    + "beacons stay off the map by themselves. They still set the spot for the "
                    + "test marker.",
    };

    private static final String[] ATAK = {
            "APRS2TAK sends each station to ATAK as a normal map marker. Nothing leaves "
                    + "the phone. It sends two ways at once:",
            "- Its own small TAK server inside the phone (127.0.0.1, TCP port 18087). This works "
                    + "with Wi-Fi and mobile data off. Set it up once, below.",
            "- ATAK's Default input (UDP port 4242). ATAK only listens on it while the phone "
                    + "has a network, so it's just a backup.",
            "",
            "# ADD THE APRS2TAK SERVER, ONE TIME",
            "1. ATAK menu, Settings, Network Preferences, Manage Server Connections.",
            "2. Tap the + (Add) button.",
            "3. Name: APRS2TAK. Address: 127.0.0.1",
            "4. Open Advanced options. Set the protocol to TCP (not SSL) and the port to 18087 "
                    + "(not 8087, which ATAK uses itself).",
            "5. No username, password or certificate. Save it and make sure it's checked.",
            "6. With the bridge RUNNING, the connection turns green. STATUS here shows "
                    + "ATAK [LINKED].",
            "",
            "! The server is only reachable from inside this phone. Other devices and "
                    + "networks can't connect to it.",
            "",
            "> If you also use a real TAK server, keep it. ATAK can be connected to both.",
            "",
            "# THE BACKUP INPUT",
            "1. ATAK menu, Settings, Network Preferences, Manage Inputs.",
            "2. The input named Default, 0.0.0.0:4242:udp, should be there and checked.",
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
            "# SHARE WITH A MESH (OPTIONAL)",
            "Normally stations only show in this phone's ATAK. If your ATAK devices share a "
                    + "network, like an OpenMANET or other batman-adv mesh, APRS2TAK can also send "
                    + "every station to ATAK's SA multicast, so every ATAK on it sees them. No TAK "
                    + "server needed.",
            "1. Join the mesh's Wi-Fi on this phone.",
            "2. BRIDGE 4, Share on mesh: ON. Android 17 asks for Nearby devices: allow it.",
            "3. BRIDGE 2, Send test marker. It should show on every ATAK on the mesh.",
            "- The other devices need ATAK's SA Multicast input (239.2.3.1:6969) checked. "
                    + "It is by default.",
            "- BRIDGE 5 changes the address, port and TTL. TTL 1 is right for one network.",
            "- Each station goes out at most every 30 s (sooner if it moved), to spare slow links.",
            "- It only uses Wi-Fi (or Ethernet), never mobile data. MESH under STATUS shows it working.",
            "! Anyone on that network can see the stations. APRS is public anyway.",
            "@mesh|Share on mesh on/off",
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
            "1. APRSdroid's Log shows Received lines (or PocketPacket's Stations heard fills up)? If not, it is a radio problem (Help 3 or 4). Also check CONFIG 7 (APRS source) matches your app.",
            "2. STATUS SENT goes up here? If not, check the bridge is RUNNING and APRSdroid is "
                    + "really running (not paused by battery saving).",
            "3. Send test marker shows in ATAK? If not, check STATUS shows ATAK [LINKED] "
                    + "(Help 5) and that ATAK is open.",
            "",
            "# SENT GOES UP, BUT NOTHING IN ATAK",
            "- STATUS shows ATAK [WAITING]? ATAK isn't connected to the APRS2TAK server. "
                    + "Add it, or check it's enabled (Help 5).",
            "- Works on Wi-Fi but not without it? That's the same thing: without the server, "
                    + "ATAK only hears APRS2TAK while the phone has a network.",
            "- ATAK [ERROR]? Another app is using port 18087. Close it, then turn the bridge "
                    + "off and on.",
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
            "- Set APRS2TAK and your APRS app to Unrestricted battery (Help 6).",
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
            "APRS2TAK shows APRS stations heard by APRSdroid or PocketPacket on the ATAK map, with real APRS "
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
