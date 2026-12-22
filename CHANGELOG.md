# Changelog

## 1.0.1 — 2026-12-22

Bug fixes, battery improvements, and polish across live tiles, 6-column mode, and work profiles.

### Live tiles & battery
- Fixed Clock and Calendar tiles showing stale time after the phone wakes from sleep; now updates immediately on wake, minute tick, time/timezone change, and resume
- Stopped live tile flip and slideshow loops from waking the app in the background when you are in other apps
- Fixed paused music notifications staying stuck as "now playing" on Android 13+ by checking active playback state
- Fixed all-day calendar events shifting by a day in timezones west of UTC
- Fixed Photos tile never refreshing when you take new photos
- Fixed the newest notification being skipped on an app tile's first flip

### Start screen, app list & settings
- Fixed tapping the Photos tile doing nothing when photo permission is declined (it now always opens your gallery app)
- Fixed permanently denied Calendar/Photos permissions silently doing nothing in Welcome and Settings (now opens Android App Info)
- Fixed empty-space tap/long-press hit-testing on Start after switching "Show more tiles" (4 ↔ 6 columns)
- Fixed text clipping and overlap on medium live tiles in 6-column mode
- Fixed the off-screen App List Back handler intercepting Back presses on the Start screen
- Fixed Home button returning to App List or Settings when leaving another app (now returns cleanly to Start)
- Added a two-tap confirmation to "reset start screen" so it can't be triggered by accident
- Fixed soft keyboard staying open over Settings or the app context menu when searching
- Eliminated cold-start tile jump and the 16dp jump when starting to drag an already-selected tile

### Reliability & work profiles
- Added DataStore corruption/IO error handling and removed blocking main-thread disk read on startup
- Isolated notification counts, previews, and uninstall events between Personal and Work profiles, and added a subtle "work" badge in the app list
- Moved package resolution and notification scanning off the main thread, added memory-trim icon cache eviction, and refresh app labels on language change

## 1.0.0 — 2026-12-21

First release of **FlatStart**, a Windows Phone–style tile home screen for Android 8.0+.

### Start screen
- Live tiles in small, medium and wide sizes, packed in 2×2 blocks like Windows Phone
- Long-press a tile to unpin, resize or drag it; the other tiles re-pack around it
- Turnstile animation when opening apps; tiles swing back when you return

### Live tiles
- Any app tile shows its notification count and flips to preview the latest messages
- Music and podcast apps flip to show what's playing
- Clock tile with the next alarm; Calendar tile flips to your next event
- Photos tile with a slideshow of your latest pictures
- "Live notification previews" switch to show counts only, for privacy

### All apps
- Swipe left for an A–Z list with search, a letter jump grid, and pin / app info / uninstall

### Look and feel
- 20 accent colours, dark or light background, optional 6-column grid, monochrome icons
- Selawik font (Microsoft's open-source Segoe stand-in, SIL OFL)

### Setup
- First-run welcome screen for home app, notification, calendar and photo access
