# TubeFit

TubeFit is a lightweight Android app for following YouTube channels and watching videos in a focused embedded player.

## Features

- **Channel feed**: Add YouTube channels by URL, `@handle`, or channel ID (`UC...`) and browse recent uploads via the channel RSS feed.
- **QR code add**: Scan a QR code containing a channel URL/handle/ID or a video link to add it quickly.
- **Saved videos**: Save YouTube video links manually or by sharing a link to TubeFit from another app.
- **Central categories**: A single shared category list is used for both channels and saved videos (stored locally in Room).
- **Google Sheet sync (no official Google Sheets API)**: Sync categories, channels, and saved videos from a user-configured Google Sheet using the public `gviz/tq` JSON endpoint.
- **Pull to refresh**: Pull down on the **Channels** or **Saved** list to sync from the configured sheet.
- **Bottom navigation**: Switch between **Channels** and **Saved** from the main screen.
- **Embedded player**: Plays videos inside the app using a YouTube embed (no external browser handoff for in-app playback).
- **Custom player overlay controls**:
  - Play/pause, rewind/forward 10s, seek bar
  - Fullscreen toggle
  - Draggable control panel
  - **System volume up/down** buttons (controls Android media volume)
  - **Quality selector** (uses available YouTube embed quality levels when provided by the player)
- **Material 3 Expressive UI**: Built with a Material 3 Expressive theme and expressive loading indicators for loading/sync states.

## Google Sheet sync

The app reads sheet data from the public gviz endpoint (no official Google Sheets API):

```text
https://docs.google.com/spreadsheets/d/<SHEET_ID>/gviz/tq?gid=<GID>&headers=1&tqx=out:json
```

### Setup

1. Open the app menu → **Sheet source**.
2. Paste a Google Sheet URL (or the sheet ID). The app extracts the spreadsheet ID automatically from URLs like:
   `https://docs.google.com/spreadsheets/d/<ID>/edit?gid=0#gid=0`
3. Set the tab **gid** for each data tab (configurable per user/sheet).
4. Use **Sync from sheet** (or pull to refresh on Channels/Saved).

### Expected tab format

Headers are supported (first row). Default gids match the provided test sheet:

- **Categories** (default gid `0`): `Name`
- **Channels** (default gid `532800483`): `URL`, `Category`
- **Saved videos** (default gid `993636027`): `URL`, `Title` (optional), `Category`
  - Also accepts the legacy 2-column layout: `URL`, `Category`

Notes:
- Channel `URL` can be a channel URL, `@handle`, or channel ID (`UC...`); it is resolved to a channel on sync.
- Saved video `URL` can be a YouTube video URL or video ID. If `Title` is blank, a fallback title is used.
- Categories from the sheet are imported into the central category list; item categories are applied/updated on sync.

## How it works

- Channel metadata and videos are resolved from public YouTube pages/RSS feeds.
- Sheet sync fetches configured tabs via the public gviz JSON endpoint and imports rows into the local database.
- Videos are played in a `WebView` with the YouTube IFrame API.
- Channels, saved videos, and categories are stored locally using Room.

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

- `app/src/main/java/com/tubefit/app/` - Activities, fragments, adapters, Room entities/DAOs, YouTube/sheet sync utilities
- `app/src/main/res/layout/` - UI layouts
- `app/src/main/res/drawable/` - Icons and drawables
- `app/src/main/res/menu/` - Menu resources

## Notes

- Video quality options depend on what the YouTube embed exposes at runtime; some videos may only show limited options.
- Volume buttons adjust the device's media stream volume (not a YouTube-only volume setting).
- The Google Sheet must be accessible publicly (or otherwise readable via the gviz endpoint) for sync to work.
