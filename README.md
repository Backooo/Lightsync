![Lightsync](docs/banner.svg)

Lightsync syncs Philips Hue lights with the picture on an Android TV device. It reads the screen, works out a color for each light and streams the colors to the Hue Bridge about 50 times per second.

![Screenshot](docs/screenshot.png)

## Requirements

- Android TV 10 or newer, tested on an Nvidia Shield TV Pro with Android 11
- Hue Bridge v2 or Pro
- Philips Hue color lights in an entertainment area.

## Install

1. Install the Downloader app from the Play Store on the TV.
2. Enter the code **`8259195`**. and download the [apk](https://github.com/Backooo/Lightsync/releases/latest/download/lightsync.apk).
3. Allow Downloader to install apps when Android asks, then install Lightsync.

## Setup

1. In the Hue app, create an entertainment area under Settings → Entertainment areas and place the lights roughly where they stand around the TV.
2. In Lightsync, choose **Find and pair Hue Bridge**, press the button on the bridge, then choose **Pair**.
3. Choose the entertainment area.
4. Choose **Start syncing** and allow screen capture. Android asks for this on every start, unless [automatic start](#automatic-start) is set up.

Syncing keeps running in the background while another app plays the video. **Play test video** opens a short film for checking the result.

## Settings

| Setting | Options |
|---|---|
| Brightness | 25 to 100% |
| Response | Calm, Normal, Fast: how quickly the lights follow the picture |
| Colors | Natural, Vivid, HDR compensation: how strongly colors are saturated |
| Start automatically | Off, On: see below |

### Automatic start

With **Start automatically** turned on, syncing starts after the TV boots and again after Android ended it. Android needs two one-time permissions for this, set from a computer with [adb](https://developer.android.com/tools/adb):

```bash
adb shell appops set io.github.backooo.lightsync PROJECT_MEDIA allow
adb shell appops set io.github.backooo.lightsync SYSTEM_ALERT_WINDOW allow
```

The first one lets Lightsync capture the screen without asking each time, the second one lets it start from the background. Lightsync does not draw over other apps. To undo them, run the same commands with `default` instead of `allow`.

When syncing restarts during a video, the video app loses focus for a fraction of a second, and some players may pause.

## How it works

- Android's screen capture (MediaProjection) delivers the picture at 160×90 pixels.
- Black bars from letterboxed or portrait videos are detected and left out.
- Each light gets its own part of the picture, based on its position in the entertainment area. Left and right pick the column, height picks the row, and lights further from the TV get a larger section.
- Colors are averaged in linear light, with vivid pixels weighted higher so that mixed scenes do not turn grey. Near-black parts of the picture keep the light dark; small bright details such as stars in space still add a little light.
- The colors are smoothed and sent through the Hue Entertainment API as encrypted UDP (DTLS) on the local network.
- When the screen turns off, syncing pauses and reconnects once it is back on.

Frames are processed in memory and discarded right away; the app writes no images or cache files to storage. It connects only to the Hue Bridge on the local network.

## Known issues

- **Copy protection:** Streams with DRM, such as Netflix or Disney+, reach the app as a black picture.
- **Tunneled playback** hides the video from screen capture. If the app reports mostly black frames, turn it off in the player settings of the video app.
- **Low memory:** When memory runs low, Android ends all background services of the same priority at once, Lightsync included. On an Nvidia Shield this happened during 4K HDR playback and when going to sleep, together with SmartTube, the Stremio server and Plex. Lightsync itself uses about 45 MB. Android only grants screen capture again after a confirmation, so opening Lightsync asks for it right away and then returns to the previous app. [Automatic start](#automatic-start) avoids this. Closing media servers that are not needed leaves more room.
- **HDR videos:** On the Shield, some HDR videos stop with a MediaCodec decoder error, also when Lightsync is not running.

## Build

```bash
./gradlew assembleDebug
```

`./gradlew testDebugUnitTest` runs the tests; they need python3 and openssl.

## License

[MIT](LICENSE)
