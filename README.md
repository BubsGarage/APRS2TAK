# APRS2TAK

Shows APRS stations heard by **APRSdroid** on the **ATAK** map, with their real APRS symbols. Everything runs on the phone: no internet, no TAK server, no laptop, and no ATAK plugin, so it works with the regular Play Store ATAK-CIV and alongside your other plugins.

A **Hamer Radio Labs** project, from Bub's Garage.

![APRS2TAK showing APRS stations in ATAK](screenshot.png)

```
radio ──► APRSdroid (decodes APRS) ──► APRS2TAK ──► ATAK map (127.0.0.1:4242 UDP)
```

<p align="center">
  <img src="docs/screenshot-main.png" width="300" alt="APRS2TAK main menu">
</p>

## What you need

- An Android phone with **ATAK-CIV** (Play Store or tak.gov)
- **APRSdroid**, set up and receiving APRS (radio + audio interface such as a DigiRig, a Bluetooth TNC, or APRS-IS)
- From the [latest release](https://github.com/BubsGarage/APRS2TAK/releases/latest): `APRS2TAK.apk` and `aprs-iconset.zip`

## Install

1. **Install the app.** Copy `APRS2TAK.apk` to the phone and open it. Android will ask you to allow installing from that source (Files, Chrome, etc.); allow it.
2. **Import the APRS symbols into ATAK.** Copy `aprs-iconset.zip` to the phone (e.g. the Download folder). In ATAK: **☰ → Import → Local SD**, then pick `aprs-iconset.zip`. Restart ATAK. In Point Dropper you should now see an iconset named **APRS**.
3. **Check ATAK's input.** In ATAK: **Settings → Network Preferences → Network Connection Preferences → Manage Inputs**. The **Default** input `0.0.0.0:4242:udp` must be present and checked. It is by default.
4. **Battery settings.** Set both APRSdroid and APRS2TAK to **Unrestricted** battery, so the phone doesn't pause them in the background. APRS2TAK's **CONFIG → Battery** item takes you straight there.

## Use

1. Open **APRS2TAK**. It runs a quick system check, then starts the bridge (turn that off with **CONFIG → Auto-start bridge**).
2. Start **APRSdroid** as usual.
3. Open ATAK. Stations appear as they're heard. Tap one to see its symbol code and raw packet in its remarks.

**First time?** Tap **BRIDGE → Send test marker**. A test station appears in ATAK about 100 m north of you. A real APRS symbol means everything works; a yellow clover means the iconset still needs importing.

## Features

- **Real APRS symbols**, including common overlays (`I&` iGate, `R&` RX-only iGate, `L&` LoRa iGate, `1#` fill-in digi). Reads regular, compressed, Mic-E, object, item and third-party packets.
- **System check** at startup and under **HELP → System check**: APRSdroid and ATAK installed, bridge running, notifications, battery, callsign. Tap a `[FAIL]` line to fix it.
- **Test marker** to prove the APRS2TAK → ATAK link and the iconset without a radio.
- **Recent stations** list with each station's symbol, last heard time, count and raw packet.
- **Built-in help and troubleshooting**, organized by symptom.
- **Settings:** your callsign (optional, hides your own beacon), how long stations stay on the map, auto-start, 14 color themes and CRT scan lines.

## Settings

- **My callsign (optional)**: enter the exact callsign and SSID APRSdroid beacons as (e.g. `N0CALL-7`) to hide that station, since ATAK already shows your position. Your other stations (home, iGate, digi) still show. Leave it blank to show everything.
- **Keep on map**: how long a station stays after its last beacon (5 minutes to 24 hours, default 30 minutes). Tap ◄ / ► to step, or the item to pick from a list. Takes effect on each station's next beacon.
- **Color theme**: 14 HRL DOS themes. Default is dark orange.

<p align="center">
  <img src="docs/screenshot-themes.png" alt="Some of the color themes">
</p>

## Troubleshooting

The app's **HELP → Troubleshooting** page covers each of these in more detail.

- **Nothing shows up**: follow the chain. Does APRSdroid's Log show *Received* lines? Does APRS2TAK's SENT counter go up? Does the test marker show in ATAK? The first "no" is where the problem is.
- **SENT goes up but ATAK shows nothing**: check the Default 4242 UDP input (Install step 3) and restart ATAK.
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
