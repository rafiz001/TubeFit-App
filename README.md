# TubeFit

TubeFit is a lightweight Android app for following YouTube channels and watching videos in a focused embedded player.

## Features

- **Channel feed**: Add YouTube channels by URL, `@handle`, or channel ID (`UC...`) and browse recent uploads via the channel RSS feed.
- **QR code add**: Scan a QR code containing a channel URL/handle/ID from the Add Channel dialog to add it quickly.
- **Saved videos**: Save YouTube video links manually or by sharing a link to TubeFit from another app.
- **Bottom navigation**: Switch between **Channels** and **Saved** from the main screen.
- **Embedded player**: Plays videos inside the app using a YouTube embed (no external browser handoff for in-app playback).
- **Custom player overlay controls**:
  - Play/pause, rewind/forward 10s, seek bar
  - Fullscreen toggle
  - Draggable control panel
  - **System volume up/down** buttons (controls Android media volume)
  - **Quality selector** (uses available YouTube embed quality levels when provided by the player)

## How it works

- Channel metadata and videos are resolved from public YouTube pages/RSS feeds.
- Videos are played in a `WebView` with the YouTube IFrame API.
- Saved channels/videos are stored locally using Room.

## Build

### Requirements

- Android Studio (or Android SDK + Gradle)
- JDK 17
- Android SDK 36

### Build from command line

```bash
gradle assembleDebug
```

The APK will be generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

> If your environment uses a non-default JDK, point `JAVA_HOME` to a JDK 17 installation before building.

## Project structure

- `app/src/main/java/com/tubefit/app/` - Activities, fragments, adapters, Room entities/DAOs, YouTube utilities
- `app/src/main/res/layout/` - UI layouts
- `app/src/main/res/drawable/` - Icons and drawables
- `app/src/main/res/menu/` - Menu resources

## Notes

- Video quality options depend on what the YouTube embed exposes at runtime; some videos may only show limited options.
- Volume buttons adjust the device's media stream volume (not a YouTube-only volume setting).
