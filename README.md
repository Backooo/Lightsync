![Lightsync](docs/banner.svg)

Lightsync syncs Philips Hue lights with the picture on an Android TV device. It reads the screen, works out a color for each light and streams the colors to the Hue Bridge about 50 times per second.

![Screenshot](docs/screenshot.png)

## Requirements

- Android TV 10 or newer, tested on an Nvidia Shield TV Pro with Android 11
- Hue Bridge v2 or Pro
- Philips Hue color lights in an entertainment area. Lights from other brands, such as IKEA TRÅDFRI, cannot join an entertainment area.

## Install

1. Install the Downloader app from the Play Store on the TV.
2. Enter the code **`8259195`**. It opens [this link](https://github.com/Backooo/Lightsync/releases/latest/download/lightsync.apk), which always points to the latest version.
3. Allow Downloader to install apps when Android asks, then install Lightsync.

When a new version is released, an update button appears at the top of the app.

## Setup

1. In the Hue app, create an entertainment area under Settings → Entertainment areas and place the lights roughly where they stand around the TV.
2. In Lightsync, choose **Find and pair Hue Bridge**, press the button on the bridge, then choose **Pair**.
3. Choose the entertainment area.
4. Choose **Start syncing** and allow screen capture. Android asks for this on every start.

Syncing keeps running in the background while another app plays the video. **Play test video** opens a short film for checking the result.

## Settings

| Setting | Options |
|---|---|
| Brightness | 25 to 100% |
| Response | Calm, Normal, Fast: how quickly the lights follow the picture |
| Colors | Natural, Vivid, HDR compensation: how strongly colors are saturated |

## How it works

- Android's screen capture (MediaProjection) delivers the picture at 160×90 pixels.
- Black bars from letterboxed or portrait videos are detected and left out.
- Each light gets its own part of the picture, based on its position in the entertainment area. Left and right pick the column, height picks the row, and lights further from the TV get a larger section.
- Colors are averaged in linear light, with vivid pixels weighted higher so that mixed scenes do not turn grey. Near-black parts of the picture keep the light dark; small bright details such as stars in space still add a little light.
- The colors are smoothed and sent through the Hue Entertainment API as encrypted UDP (DTLS) on the local network.
- When the TV goes to standby, syncing pauses and reconnects once the screen is back on.

Frames are processed in memory and discarded right away; the app writes no images or cache files to storage. It connects only to the Hue Bridge on the local network and, when opened, to GitHub to look for a new version. The certificate of the bridge is stored during pairing and checked on every later connection.

## Known issues

- **Copy protection:** Streams with DRM, such as Netflix or Disney+, reach the app as a black picture.
- **Tunneled playback** hides the video from screen capture. If the app reports mostly black frames, turn it off in the player settings of the video app.
- **Standby on the Nvidia Shield:** The Shield ends running apps when it goes to sleep, and Android only grants screen capture again after a confirmation. To keep syncing across standby, Lightsync holds a wake lock while syncing is on, so the Shield does not fully sleep and uses a little more power in standby. Stop syncing to let it sleep fully.
- **HDR videos in SmartTube:** On the Shield, some HDR videos stop with a MediaCodec decoder error, also when Lightsync is not running. Turning off HDR in SmartTube plays them in SDR.

## Build

```bash
./gradlew assembleDebug
```

`./gradlew testDebugUnitTest` runs the tests; they need python3 and openssl.

## License

[MIT](LICENSE)
