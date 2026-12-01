<div align="center">

# Habitat

**A quiet Android home screen built around your daily habits.**

Clock and weather on top, your habits one tap away, then your day, your goals and your apps.
Nothing else.

![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

<img src="docs/screenshots/fresh-install.png" width="200" alt="A fresh install on the Plum mix theme">
&nbsp;
<img src="docs/screenshots/theme-beach.png" width="200" alt="Habits on the light Beach theme">
&nbsp;
<img src="docs/screenshots/yesterday-question.png" width="200" alt="The morning question on the square Hoefel theme">
&nbsp;
<img src="docs/screenshots/themes-grid.png" width="200" alt="Some of the 26 themes">

</div>

---

## Why

Most launchers are about apps. Habitat is about the few things you want to do every day,
and the bigger things you keep meaning to do one day. It replaces your phone's home screen,
so every time you unlock the phone you see how your day is going before you see a single app icon.

## What it does

| | |
|---|---|
| **Habits card** | One round button per habit. Tap to log (a glass of water, meds taken), hold to open its window. Habits glow yellow, then red, when they fall behind the pace of your waking hours. |
| **Habit day** | Habits turn over at the time you choose (03:00 by default), so a tick after midnight still counts for the day before. The next morning Habitat asks about anything you forgot to tick. |
| **Agenda** | Today's events from every calendar on the phone (read only), plus your own one-time or recurring tasks. Swipe left to mark done, swipe right to move a task to tomorrow. Tap **Today** for a month calendar to look at any other day. |
| **Quests** | Optional. Habits earn points; spend them to unlock goals you set for yourself (a new plant, a weekend trip). One goal active at a time, with steps and a gentle deadline. |
| **Apps** | Icon-only folders, a strip of the letters (plus # for numbers and symbols) and a search bar that opens the app when only one matches. Drag along the letters to scrub, drag apps between folders, drop them on the trash to hide or uninstall. |
| **26 themes** | 19 dark and 7 light, each with its own ground, accent and font. Every theme is tested for readable contrast. |
| **Respects the phone** | 12 or 24 hour clock, °C or °F and city names follow your phone's settings. |
| **Private by default** | Everything lives in one file on the phone. No account, no ads, no tracking. Weather comes from Open-Meteo without a key. |

## Install

1. Download the `Habitat-<version>.apk` file from the [latest release](https://github.com/hoefelsec/habitat/releases/latest) on your phone, or build it yourself (below).
2. Open it on your phone and allow installing from that source when Android asks.
3. Press the home button and choose **Habitat** as the home app, or open
   Settings (hold the clock) and use **Home app, Choose**.

The [User guide](docs/USER_GUIDE.md) walks through every screen and gesture. What changed in each version is in [CHANGELOG.md](CHANGELOG.md). Updates install over the old version and keep your data.

## Build

```bash
./gradlew assembleDebug
```

Needs JDK 17 and the Android SDK (compileSdk 35). The APK lands in
`app/build/outputs/apk/debug/`. The [Developer guide](docs/DEVELOPER_GUIDE.md) covers setup,
the code layout, the game rules, release signing, running your own sync backend and how to
add themes and icons.

```bash
./gradlew testDebugUnitTest
```

runs the rules tests (habits, points, tasks, sync documents, theme contrast).

## Documentation

- [User guide](docs/USER_GUIDE.md): everything you can tap, hold and swipe.
- [Developer guide](docs/DEVELOPER_GUIDE.md): build, architecture, data model, customising and forking.

## Built with

Kotlin, Jetpack Compose and Material 3 with a fully custom theme, kotlinx.serialization,
Firebase Auth and Firestore (optional sync), Open-Meteo for weather, and Android's own
calendar provider and `LauncherApps`.

## License

The code is released under the [MIT License](LICENSE): use it, change it, ship it, sell it,
as long as the copyright notice stays with it.

The bundled fonts, Montserrat and Plus Jakarta Sans, are under the SIL Open Font License; their
licences are in [`licenses/`](licenses/). The MIT License covers code, not names or brands: the
Hoefel theme is modelled on the Hoefel Security brand colours and is included as a theme
example only.
