![Lightsync](docs/banner.svg)

Syncs Philips Hue lights with whatever is on screen on an Nvidia Shield. I wanted this for Stremio and SmartTube without buying the Hue sync box.

So far it has only run in the Android TV emulator against a fake bridge. If you try it on a real Shield, open an issue and tell me what happened.

![Screenshot](docs/screenshot.png)

## What you need

- Nvidia Shield on Android 10 or newer. Other Android TV boxes might work, I haven't tried.
- The square Hue Bridge (v2 or Pro). The old round one can't do this.
- Color bulbs, set up as an entertainment area in the Hue app.

## Install

Open this in the [Downloader](https://www.aftvnews.com/downloader/) app on the Shield:

```
https://github.com/Backooo/Lightsync/releases/latest/download/lightsync.apk
```

Or use adb:

```bash
adb install lightsync.apk
```

Then pair the bridge, pick your entertainment area, start syncing and open your video app.

Android asks for screen capture permission every time you start. To skip that:

```bash
adb shell appops set io.github.backooo.lightsync PROJECT_MEDIA allow
```

## Known problems

- Netflix, Prime Video and Disney+ don't work. They block screen capture.
- If the lights stay dark in Stremio or SmartTube, turn off tunneled playback there.
- Some Dolby Vision streams may come through black. Try an HDR10 or SDR version.
- If HDR looks washed out, set Colors to "HDR compensation".
- It only sees the Shield's own picture, not the TV's apps or other HDMI inputs.

## Build

You need JDK 17+ and Android SDK 34. The tests also use `python3` and `openssl`.

```bash
./gradlew testDebugUnitTest assembleDebug
```

`tools/fake_bridge.py` is the fake bridge, in case you don't have a real one handy.

## License

[MIT](LICENSE). Not affiliated with Philips Hue, Signify or Nvidia.
