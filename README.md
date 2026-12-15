# APRS2TAK

Shows APRS stations heard by **APRSdroid** or **PocketPacket** on the **ATAK** map, with their real APRS symbols. Everything runs on the phone, even with Wi-Fi and mobile data off: no internet, no outside TAK server, no laptop, and no ATAK plugin, so it works with the regular Play Store ATAK-CIV and alongside your other plugins.

A **Hamer Radio Labs** project, from Bub's Garage.

![APRS2TAK showing APRS stations in ATAK](screenshot.png)

```
radio ──► APRSdroid or PocketPacket (decodes APRS) ──► APRS2TAK ──► ATAK map
                                                        (built-in TAK server 127.0.0.1:18087 TCP,
                                                         plus ATAK's 4242 UDP input as a backup)
```

<p align="center">
  <img src="docs/screenshot-main.png" width="300" alt="APRS2TAK main menu">
</p>

## What you need

- An Android phone with **ATAK-CIV** (Play Store or tak.gov)
- An APRS app receiving APRS: **APRSdroid** (radio + audio interface such as a DigiRig, a Bluetooth TNC, or APRS-IS), or **PocketPacket** in APRS mode (DigiRig or Bluetooth KISS TNC, with its own built-in modem)
- From the [latest release](https://github.com/BubsGarage/APRS2TAK/releases/latest): `APRS2TAK-<version>.apk` (for example `APRS2TAK-1.5.3.apk`) and `aprs-iconset.zip`

## Install

1. **Install the app.** Copy `APRS2TAK-<version>.apk` to the phone and open it. Android will ask you to allow installing from that source (Files, Chrome, etc.); allow it.
2. **Import the APRS symbols into ATAK.** Copy `aprs-iconset.zip` to the phone (e.g. the Download folder). In ATAK: **☰ → Import → Local SD**, then pick `aprs-iconset.zip`. Restart ATAK. In Point Dropper you should now see an iconset named **APRS**.
3. **Add the APRS2TAK server in ATAK (one time).** In ATAK: **Settings → Network Preferences → Manage Server Connections → +**. Name `APRS2TAK`, address `127.0.0.1`. Under **Advanced options**, set the protocol to **TCP** (not SSL) and the port to **18087**. No username, password or certificate. Save it and leave it checked. With the bridge running, the connection turns green and APRS2TAK's STATUS shows **ATAK [LINKED]**.
   - This server only listens inside the phone; other devices can't reach it. You can keep any real TAK server connection alongside it.
   - Why: ATAK only listens on its UDP inputs (like `0.0.0.0:4242:udp`) while the phone has Wi-Fi or data. A server connection to 127.0.0.1 keeps working with no network at all. APRS2TAK still sends to 4242 too, as a backup.
4. **Battery settings.** Set APRS2TAK and your APRS app to **Unrestricted** battery, so the phone doesn't pause them in the background. APRS2TAK's **CONFIG → Battery** item takes you straight there.

## Use

1. Open **APRS2TAK**. It runs a quick system check, then starts the bridge (turn that off with **CONFIG → Auto-start bridge**).
2. Start **APRSdroid**, or **PocketPacket** in APRS mode, as usual. **CONFIG → APRS source** picks which one APRS2TAK listens to (default: Both).
3. Open ATAK. Stations appear as they're heard. Tap one to see its symbol code and raw packet in its remarks.

**First time?** Tap **BRIDGE → Send test marker**. A test station appears in ATAK about 100 m north of you. A real APRS symbol means everything works; a yellow clover means the iconset still needs importing.

## Staying up to date

APRS2TAK checks this repo's releases once a day and shows an **UPDATE** banner when a new version is out (**CONFIG 8** checks right away, **CONFIG 9** turns the daily check off). Tap it, then **Download & install**: APRS2TAK downloads the new version itself (with a progress bar), checks it really is a newer APRS2TAK, and opens Android's installer. It installs over the old version and keeps your settings. The first time, Android asks you to allow APRS2TAK to install apps (**Allow from this source**). The check only reads GitHub's public release list and sends nothing about you or the phone.

You can also let [Obtainium](https://github.com/ImranR98/Obtainium) watch `https://github.com/BubsGarage/APRS2TAK`, or click **Watch → Custom → Releases** on GitHub to get an email for each release.

## New in 1.6.0

- **Share on mesh (BRIDGE 4, off by default).** Also sends every station as CoT over UDP multicast, by default to ATAK's SA multicast group `239.2.3.1:6969`. Every ATAK on the same network (an OpenMANET or other batman-adv mesh, for example) then sees the APRS stations live, with no TAK server. BRIDGE 5 sets the address, port and TTL (1 by default: one network or a batman-adv mesh). It only uses Wi-Fi or Ethernet, never mobile data; each station goes out at most every 30 seconds unless it moved; and the test marker goes out too. On Android 17, turning it on asks for the Nearby devices (local network) permission. Thanks to Ethan for the idea.

## New in 1.5.5

Reliability fixes from a code review:
- The built-in TAK server gives each ATAK connection its own queue, so a connection that stops reading can't freeze forwarding anymore; one that takes nothing for a minute is closed (ATAK reconnects by itself). Turning the bridge off and on quickly no longer leaves extra server threads behind.
- Positions from other apps are checked before they go on the map (real coordinates, sensible callsign and packet lengths).
- The station screens can't catch a station half-way through an update.
- Updates: only https downloads, any download error ends the download (it can't get stuck on "Downloading"), and when the phone is offline the daily check waits an hour before trying again.
- Tapping a row while the screen refreshes always opens the row you pressed.

## New in 1.5.4

- After an update, APRS2TAK says **Updated to vX** once at the bottom of the screen, so you know it worked.

## New in 1.5.3

- **Updates install from inside the app.** No more browser downloads that get stuck: the Update page downloads the new version, shows progress, and opens Android's installer. If something goes wrong, there's still a button to download it in the browser.
- Release files are now named with their version, e.g. `APRS2TAK-1.5.3.apk`.

## New in 1.5.2

- Updated app icon: bigger HRL lettering with the stripes and an orange **2TAK**.

## New in 1.5.1

- New app icon: the HRL badge with **2TAK** underneath, so it's easy to tell apart from PocketPacket.
- Small help-text fixes and updated screenshots.

## New in 1.5

- **Update check.** APRS2TAK tells you when a new version is on GitHub, with the release notes and a download button (CONFIG 8 and 9).

## New in 1.4

- **Works with no network.** APRS2TAK now runs its own tiny TAK server inside the phone (127.0.0.1:18087, TCP). Add it once in ATAK (Install step 3) and stations show with Wi-Fi and mobile data off. Before, ATAK ignored APRS2TAK whenever the phone was offline.
- When ATAK connects or reconnects, it gets every station that isn't stale yet, so the map fills right away.
- STATUS shows **ATAK [LINKED] / [WAITING]**, and the system check has an **ATAK link** line.

## New in 1.3

- **PocketPacket as a source.** PocketPacket (Hamer Radio Labs) decodes APRS on the phone itself and shares positions the same way APRSdroid does. Set **CONFIG 7 → APRS source** to APRSdroid, PocketPacket or Both. Help has a PocketPacket setup page.
- PocketPacket's own beacons stay off the map automatically (it tells APRS2TAK its call when it starts).

## Features

- **Real APRS symbols**, including common overlays (`I&` iGate, `R&` RX-only iGate, `L&` LoRa iGate, `1#` fill-in digi). Reads regular, compressed, Mic-E, object, item and third-party packets.
- **System check** at startup and under **HELP → System check**: your APRS app and ATAK installed, data arriving from it, bridge running, notifications, battery, callsign. Tap a `[FAIL]` line to fix it.
- **Test marker** to prove the APRS2TAK → ATAK link and the iconset without a radio.
- **Recent stations** list with each station's symbol, last heard time, count and raw packet.
- **Built-in help and troubleshooting**, organized by symptom.
- **Settings:** your callsign (optional, hides your own beacon), how long stations stay on the map, auto-start, 14 color themes and CRT scan lines.

## Settings

- **APRS source**: APRSdroid, PocketPacket, or Both (default). Markers say which app heard them in their remarks.
- **My callsign (optional)**: enter the exact callsign and SSID your APRS app beacons as (e.g. `N0CALL-7`) to hide that station, since ATAK already shows your position. Your other stations (home, iGate, digi) still show. Leave it blank to show everything.
- **Keep on map**: how long a station stays after its last beacon (5 minutes to 24 hours, default 30 minutes). Tap ◄ / ► to step, or the item to pick from a list. Takes effect on each station's next beacon.
- **Color theme**: 14 HRL DOS themes. Default is dark orange.

<p align="center">
  <img src="docs/screenshot-themes.png" alt="Some of the color themes">
</p>

## Troubleshooting

The app's **HELP → Troubleshooting** page covers each of these in more detail.

- **Nothing shows up**: follow the chain. Does APRSdroid's Log show *Received* lines? Does APRS2TAK's SENT counter go up? Does the test marker show in ATAK? The first "no" is where the problem is.
- **SENT goes up but ATAK shows nothing**: check STATUS says **ATAK [LINKED]**. If it says [WAITING], add or enable the APRS2TAK server in ATAK (Install step 3).
- **Works on Wi-Fi but not without it**: same fix. Without the server connection, ATAK only hears APRS2TAK while the phone has a network.
- **Yellow clovers or green squares instead of symbols**: the iconset isn't imported, or an older copy is. Re-import `aprs-iconset.zip` from the latest release, restart ATAK, and delete the old markers.
- **One station is missing**: check **Recent stations**. Packets with no position (status, messages, telemetry) make no marker. At home, your home station may sit right under your own position arrow; search for it in ATAK's Overlay Manager.
- **The bridge stops in the background**: set both apps to Unrestricted battery and keep APRS2TAK's notification allowed.

To report a problem, open an [issue](https://github.com/BubsGarage/APRS2TAK/issues) with your phone model, Android, ATAK and APRSdroid versions, a screenshot of the system check, and the APRSdroid log line for the station.

<p align="center">
  <img src="docs/screenshot-splash-bios.png" alt="Startup splash and system check">
</p>

## Credits

- APRS symbols: the aprs.fi APRS symbol set by Heikki Hannikainen, OH7LZB, <https://github.com/hessu/aprs-symbols>. See that project's COPYRIGHT file for per-symbol sources.
- APRSdroid inter-app API: <https://aprsdroid.org/api/>
- Font: DejaVu Sans Mono, Bitstream Vera license with DejaVu changes in the public domain. See [docs/DejaVu-fonts-LICENSE.txt](docs/DejaVu-fonts-LICENSE.txt).

Screenshots of the app use the placeholder callsign N0CALL.

Not affiliated with the TAK Product Center, APRSdroid or aprs.fi.
