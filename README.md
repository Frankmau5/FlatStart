# FlatStart

**A Windows Phone–style tile home screen for Android.**

[**⬇ Download the latest APK**](https://github.com/Frankmau5/FlatStart/releases/latest)

FlatStart swaps your Android home screen for live tiles you can resize and rearrange, an A–Z app list, and Windows Phone's accent colours and animations.

<p align="center">
  <img src="docs/screenshots/start.png" width="230" alt="Start screen with live tiles">
  <img src="docs/screenshots/app-list.png" width="230" alt="A–Z app list">
  <img src="docs/screenshots/light-theme.png" width="230" alt="Light theme with orange accent">
</p>

---

## Features

### Live tiles
- **Three sizes:** small, medium and wide, laid out like the Windows Phone Start screen.
- **Notifications on any app:** tiles show the unread count and flip to preview the latest message (sender and text).
- **Now playing:** music and podcast apps flip to show the current song and artist.
- **Clock:** time and date, plus your next alarm.
- **Calendar:** today's date, flipping to your next event.
- **Photos:** a slow slideshow of your latest pictures.

### Make it yours
- Long-press a tile to **move**, **resize** or **unpin** it.
- **20 accent colours** and a **dark or light** background.
- **Show more tiles:** fit 6 medium tiles across instead of 4.
- **Monochrome icons:** white app icons, for apps that provide them (Android 13+).
- **Privacy switch:** show notification counts only, with no message text on tiles.

### All your apps
- Swipe left, or tap **→**, for an A–Z list.
- **Search** as you type. Initials work too: "gm" finds Google Maps.
- Tap a letter to open the **jump grid** and skip straight to it.
- Long-press an app to **pin it to Start**, open **app info**, or **uninstall** it.

### Feels like Windows Phone
- Tiles swing away in the **turnstile** animation when you open an app, and swing back when you return.
- **Tilt** effect when you press things.
- **Selawik** font, Microsoft's free look-alike of Segoe.

<p align="center">
  <img src="docs/screenshots/edit-mode.png" width="230" alt="Edit mode">
  <img src="docs/screenshots/jump-grid.png" width="230" alt="Letter jump grid">
  <img src="docs/screenshots/settings.png" width="230" alt="Settings">
</p>

---

## Install

FlatStart isn't on the Play Store. You install the APK file directly ("sideloading").

1. On your phone, download **`FlatStart-1.0.1.apk`** from the [latest release](https://github.com/Frankmau5/FlatStart/releases/latest).
2. Tap the file. If Android asks, allow your browser or Files app to **install unknown apps**.
3. Press **Home** and choose **FlatStart → Always**.
4. Follow the **welcome** screen. Every step is optional.

**Requirements:** Android 8.0 or newer.

<p align="center">
  <img src="docs/screenshots/welcome.png" width="230" alt="Welcome screen">
</p>

### Updating
Install the newer APK over the top. Your tiles and settings are kept.

### Going back to your old home screen
**Settings → Apps → Default apps → Home app**, then pick your old launcher. You can uninstall FlatStart afterwards like any other app.

---

## Getting around

| To… | Do this |
|---|---|
| See all apps | Swipe left on Start, or tap **→** |
| Pin an app | Long-press it in the app list → **pin to start** |
| Move a tile | Long-press it, then drag |
| Resize a tile | Long-press it, then tap the **arrow** button |
| Unpin a tile | Long-press it, then tap **✕** |
| Stop editing | Tap empty space, or press Back |
| Jump to a letter | Tap any letter square in the app list |
| Open settings | ⚙ at the top of the app list, or long-press empty space on Start |
| Back to the top of Start | Press Home while you're on Start |

---

## Permissions and privacy

FlatStart has **no internet permission**, so nothing ever leaves your phone. Every permission is optional, and the matching tile simply stays plain without it.

| Permission | Used for |
|---|---|
| Notification access | Counts, message previews and now playing on tiles. Read live, kept only in memory, never saved. |
| Calendar | The next event on the Calendar tile |
| Photos | The Photos tile slideshow |
| Uninstall apps | The **uninstall** option in the app list (Android still asks you to confirm) |

Turn off **Live notification previews** in settings to keep message text off your home screen.

---

## FAQ

**A tile isn't showing notifications.**
Open settings (⚙) → **Notification counts** → **allow access**. Message previews and now-playing only appear on **medium** and **wide** tiles.

**The Photos or Calendar tile is blank.**
Tap it, or go to settings, and allow access. The Calendar tile only flips when you have an event in the next 7 days.

**An app I just installed is missing.**
New apps appear in the list by themselves within a few seconds. Apps with no app icon of their own, like some background services, aren't listed.

**Can I use my wallpaper?**
Not yet. FlatStart uses a solid black or white background, like Windows Phone did.

---

## Building from source

You need JDK 17 and the Android SDK (API 35).

```bash
export JAVA_HOME="$HOME/.local/jdk-17/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew testDebugUnitTest lintDebug       # unit tests and lint
./gradlew assembleDebug                     # debug APK
./gradlew assembleRelease                   # signed release APK (see below)
./gradlew connectedDebugAndroidTest         # UI tests on a connected device or emulator
```

APKs end up in `app/build/outputs/apk/<debug|release>/FlatStart-<version>-<type>.apk`.

### Release signing
Release builds are signed with a key that is kept **outside** the project:

- `~/.flatstart/flatstart-release.jks`: the signing key
- `~/.flatstart/keystore.properties`: its passwords

Keep a backup of both files. Updates must be signed with the same key, or people will have to uninstall FlatStart before installing the new version. Without these files, `assembleRelease` makes an unsigned APK.

### Releasing a new version
1. In `app/build.gradle.kts`, add 1 to `versionCode` and update `versionName`.
2. Add an entry to [CHANGELOG.md](CHANGELOG.md).
3. Run `./gradlew assembleRelease`, copy the APK into `dist/`, and publish a GitHub release with it attached.

### Project layout
```
app/src/main/java/com/knrf/flatstart/
├── data/          tile models, packing, A–Z index, app list, saved settings
├── badges/        notification listener (counts, previews, now playing)
├── calendar/      next calendar event
├── photos/        recent photos
└── ui/
    ├── start/     Start screen, tiles, edit mode
    ├── applist/   A–Z list, search, jump grid, long-press menu
    ├── settings/  settings screen
    ├── onboarding/ welcome screen
    ├── anim/      turnstile animation
    └── theme/     colours, accents, fonts
```

---

## License & Credits

- FlatStart's source code is released under the [MIT License](LICENSE).
- Inspired by the Windows Phone 8.1 Start screen. FlatStart is a fan project and isn't affiliated with or endorsed by Microsoft.
- [Selawik](https://github.com/microsoft/Selawik) font by Microsoft, under the SIL Open Font License ([SELAWIK-LICENSE.txt](SELAWIK-LICENSE.txt)).
- Built with Kotlin, Jetpack Compose, DataStore, kotlinx.serialization and Coil.

See [CHANGELOG.md](CHANGELOG.md) for what's new.
