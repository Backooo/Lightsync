![Lichtsync](docs/banner.svg)

**Lichtsync überträgt die Farben deines Fernsehbilds in Echtzeit auf deine Philips-Hue-Lampen.**
Gedacht für die Nvidia Shield und Apps wie Stremio und SmartTube, ohne HDMI Sync Box und ohne Cloud.

*English: Lichtsync syncs Philips Hue lights with the screen of an Nvidia Shield. It runs entirely on your local network. The app is currently in German only.*

> **Früher Stand:** Getestet im Android-TV-Emulator mit einer simulierten Bridge. Erfahrungen mit echter Hardware sind als Issue willkommen.

![Oberfläche der App](docs/screenshot.png)

## Funktionen
- Jede Lampe folgt dem Bildbereich, der zu ihrer Position im Hue-Bereich passt
- Schwarze Balken bei Kinofilmen und Hochkant-Videos werden ignoriert
- Helligkeit, Reaktion und Farbstärke per Fernbedienung einstellbar
- Pausiert im Standby und läuft beim Aufwachen weiter
- Bleibt im Heimnetz: kein Konto, kein Tracking, keine Werbung

## Voraussetzungen
- Nvidia Shield mit Android 10 oder neuer (andere Android-TV-Geräte sind ungetestet)
- Quadratische Hue Bridge (v2 oder Pro). Die alte runde Bridge kann kein Entertainment-Streaming.
- Farbfähige Hue-Lampen und ein Entertainment-Bereich, angelegt in der Hue App unter „Sync“

## Installation
**[Neueste APK herunterladen](../../releases/latest/download/lichtsync.apk)**

In der App [Downloader](https://www.aftvnews.com/downloader/) auf der Shield diese Adresse eingeben,
die Installation unbekannter Apps erlauben und installieren:

```
https://github.com/Backooo/Lightsync/releases/latest/download/lichtsync.apk
```

<details>
<summary>Alternativ per ADB</summary>

```bash
adb connect IP-DER-SHIELD:5555
adb install -r lichtsync.apk
```

Optional, damit Android nicht bei jedem Start nach der Bildschirmaufnahme fragt:

```bash
adb shell appops set de.lichtsync.shield PROJECT_MEDIA allow
```

Rückgängig machst du das mit `default` statt `allow`.
</details>

## Benutzung
1. **Bridge koppeln:** Suche starten, die Taste auf der Bridge drücken, „Koppeln“ wählen.
2. **Bereich auswählen:** den Entertainment-Bereich deines Fernsehers.
3. **Synchronisierung starten**, die Bildschirmaufnahme bestätigen und Stremio oder SmartTube öffnen.

## Was nicht geht
| Problem | Ursache und Abhilfe |
|---|---|
| Lampen bleiben bei Netflix, Prime Video oder Disney+ dunkel | Diese Apps sperren die Bildschirmaufnahme. Lichtsync umgeht das nicht. |
| Lampen bleiben in Stremio oder SmartTube dunkel | „Tunneled Playback“ in der App ausschalten. Die Startseite von Lichtsync zeigt, wie viele Bilder schwarz ankommen. |
| Dolby Vision bleibt schwarz | Kann je nach Stream vorkommen. Einen HDR10- oder SDR-Stream wählen. |
| HDR-Farben wirken blass | „Farben“ auf „HDR-Ausgleich“ stellen. |
| Inhalte vom Fernseher selbst oder von anderen HDMI-Geräten | Lichtsync sieht nur das Bild des Geräts, auf dem es läuft. |

## So funktioniert es
```mermaid
flowchart LR
    A[Bildschirm<br/>160 × 90] --> B[Balken erkennen,<br/>Zonenfarben berechnen]
    B --> C[Glätten]
    C -->|DTLS, 50 Pakete/s| D[Hue Bridge]
    D --> E[Lampen]
```

| Datei | Aufgabe |
|---|---|
| `SyncService.kt` | Bildschirm auslesen, Verbindung halten, Farben senden |
| `ColorEngine.kt` | Schwarze Balken, Zonenfarben, Glättung |
| `HueBridge.kt` | Koppeln, Bereiche lesen, Stream starten und stoppen |
| `HueStream.kt`, `HuePacket.kt` | Verschlüsselte Verbindung und Paketformat |
| `MainActivity.kt` | Bedienung per Fernbedienung |

Das Zertifikat der Bridge wird beim Koppeln gespeichert. Danach akzeptiert die App nur noch genau dieses.

## Selbst bauen
Benötigt JDK 17 oder neuer und das Android SDK 34, für die Tests außerdem `python3` und `openssl`.

```bash
./gradlew testDebugUnitTest assembleDebug
```

`tools/fake_bridge.py` simuliert eine Hue Bridge, sodass sich ohne Hardware entwickeln lässt.

## Lizenz
[MIT](LICENSE). Verwendet [Bouncy Castle](https://www.bouncycastle.org/) für DTLS.

Dies ist ein inoffizielles Projekt ohne Verbindung zu Signify, Philips Hue, NVIDIA, Stremio oder SmartTube.
Alle Marken gehören ihren jeweiligen Inhabern.
