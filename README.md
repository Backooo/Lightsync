![Lightsync](docs/banner.svg)

**Lightsync mirrors the colors of your TV picture on your Philips Hue lights in real time.**
Built for the Nvidia Shield and apps such as Stremio and SmartTube, with no HDMI sync box and no cloud.

> **Early version:** Tested in the Android TV emulator with a simulated bridge. If you try it on real hardware, please open an issue and share how it went.

![App screen](docs/screenshot.png)

## Features
- Each light follows the part of the picture that matches its position in your Hue entertainment area
- Ignores black bars in movies and portrait videos
- Brightness, response speed and color strength are adjustable with the remote
- Pauses in standby and resumes on wake-up
- Available in English and German, following the device language
- Stays on your local network: no account, no tracking, no ads

## Requirements
- Nvidia Shield with Android 10 or later (other Android TV devices are untested)
- Square Hue Bridge (v2 or Pro). The old round bridge does not support entertainment streaming.
- Color-capable Hue lights and an entertainment area, created in the Hue app under "Sync"

## Installation
**[Download the latest APK](../../releases/latest/download/lightsync.apk)**

Open the [Downloader](https://www.aftvnews.com/downloader/) app on your Shield, enter this address,
allow installing unknown apps, and install:

```
https://github.com/Backooo/Lightsync/releases/latest/download/lightsync.apk
```

<details>
<summary>Using ADB instead</summary>

```bash
adb connect SHIELD-IP:5555
adb install -r lightsync.apk
```

Optional, to stop Android from asking for screen capture permission on every start:

```bash
adb shell appops set io.github.backooo.lightsync PROJECT_MEDIA allow
```

To undo this, use `default` instead of `allow`.
</details>

## Usage
1. **Pair the bridge:** choose "Find and pair Hue Bridge", press the button on the bridge, then choose "Pair".
2. **Pick an area:** choose your TV's entertainment area under "Entertainment area".
3. **Start syncing:** choose "Start syncing", confirm screen capture, then open Stremio or SmartTube.

## Limitations and troubleshooting
| Problem | Cause and fix |
|---|---|
| Lights stay dark in Netflix, Prime Video or Disney+ | These apps block screen capture. Lightsync does not bypass that. |
| Lights stay dark in Stremio or SmartTube | Turn off tunneled playback in that app. The Lightsync main screen shows how many captured frames are black. |
| Dolby Vision stays black | This can happen with some streams. Choose an HDR10 or SDR stream. |
| HDR colors look washed out | Set "Colors" to "HDR compensation". |
| Content from the TV itself or other HDMI devices | Lightsync only sees the picture of the device it runs on. |

## How it works
```mermaid
flowchart LR
    A[Screen<br/>160 × 90] --> B[Detect black bars,<br/>compute zone colors]
    B --> C[Smooth]
    C -->|DTLS, 50 packets/s| D[Hue Bridge]
    D --> E[Lights]
```

| File | Purpose |
|---|---|
| `SyncService.kt` | Captures the screen, keeps the connection alive, sends colors |
| `ColorEngine.kt` | Black bars, zone colors, smoothing |
| `HueBridge.kt` | Pairing, reading areas, starting and stopping the stream |
| `HueStream.kt`, `HuePacket.kt` | Encrypted connection and packet format |
| `MainActivity.kt` | Remote-friendly user interface |

The bridge's certificate is stored during pairing. After that, the app accepts only that exact certificate.

## Building
Requires JDK 17 or later and Android SDK 34. The tests also need `python3` and `openssl`.

```bash
./gradlew testDebugUnitTest assembleDebug
```

`tools/fake_bridge.py` simulates a Hue Bridge, so you can develop without any hardware.

## License
[MIT](LICENSE). Uses [Bouncy Castle](https://www.bouncycastle.org/) for DTLS.

This is an unofficial project, not affiliated with Signify, Philips Hue, NVIDIA, Stremio or SmartTube.
All trademarks belong to their respective owners.
