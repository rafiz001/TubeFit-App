# TubeFit

TubeFit is a lightweight Android app for following YouTube channels and watching saved videos in a focused embedded player. Content is managed from a single Google Sheet (sheet-sync only).

## Features

- **Category-first navigation**: Channels and Saved tabs show categories first as a 2-column grid (center-aligned boxes). Tap a category to open its items; use the back button to return to categories.
- **Channel feed**: Browse channel uploads (resolved from YouTube RSS/feed) for channels synced from the sheet.
- **Saved videos**: Watch saved YouTube videos synced from the sheet.
- **Single Google Sheet sync (no official Google Sheets API)**: Sync channels, saved videos, and categories from one public Google Sheet using the `gviz/tq` JSON endpoint. No gid input required.
- **QR code sheet setup**: Scan a QR code containing a Google Sheet link/ID in the Sheet source dialog.
- **Pull to refresh**: Pull down on the list to sync from the configured sheet.
- **Bottom navigation**: Switch between **Saved** and **Channels** from the main screen (Material 3 style).
- **Embedded player**: Plays videos inside the app using a YouTube embed (no external browser handoff for in-app playback).
- **Custom player overlay controls**:
  - Play/pause, rewind/forward 10s, seek bar
  - Fullscreen toggle
  - Draggable control panel
  - **System volume up/down** buttons (controls Android media volume)
  - **Quality selector** (uses available YouTube embed quality levels when provided by the player)
- **Material 3 / edge-to-edge UI**: Material 3 theme with edge-to-edge layout handling for modern Android status/navigation bars.

## Google Sheet sync

The app reads sheet data from the public gviz endpoint (no official Google Sheets API). Only the spreadsheet ID/URL is needed:

```text
https://docs.google.com/spreadsheets/d/<SHEET_ID>/gviz/tq?gid=0&headers=1&tqx=out:json
```

### Setup

1. Open the app menu → **Sheet source**.
2. Paste a Google Sheet URL (or the sheet ID), or tap **Scan QR** to scan a sheet QR code.
3. Use **Sync from sheet** (or pull to refresh).

### Single-sheet format (current)

One tab (`gid=0`) contains both sections side-by-side. Categories are taken from the `Category` columns (grouped by category name) — no separate categories sheet.

- **Channels** (columns A:B): `URL` | `Category`
- *(spacer columns)*
- **Videos** (columns E:G): `URL` | `Name` | `Category`

Example (header rows as used by the sheet):

| Channels |          |   |   | Videos |      |          |
|----------|----------|---|---|--------|------|----------|
| URL      | Category |   |   | URL    | Name | Category |

Notes:
- Channel `URL` can be a channel URL, `@handle`, or channel ID (`UC...`); it is resolved to a channel on sync.
- Video `URL` can be a YouTube video URL or video ID. If `Name` is blank, a fallback title is used.
- Categories are derived from the sheet category values and applied/updated on sync.

## How it works

- Channel metadata and videos are resolved from public YouTube pages/RSS feeds.
- Sheet sync fetches the single configured sheet via the public gviz JSON endpoint and imports rows into the local database.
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

- Content is sheet-driven (no manual in-app add/delete/category editing UI).
- Video quality options depend on what the YouTube embed exposes at runtime; some videos may only show limited options.
- Volume buttons adjust the device's media stream volume (not a YouTube-only volume setting).
- The Google Sheet must be accessible publicly (or otherwise readable via the gviz endpoint) for sync to work.
