# Habitat developer guide

How to build Habitat, how the code fits together, and how to change it or run your own copy.

- [Requirements](#requirements)
- [Build and run](#build-and-run)
- [Project layout](#project-layout)
- [Architecture](#architecture)
- [Data model](#data-model)
- [Game rules](#game-rules)
- [Tests](#tests)
- [Customising](#customising)
- [Running your own sync backend](#running-your-own-sync-backend)
- [Forking checklist](#forking-checklist)
- [Release builds and signing](#release-builds-and-signing)
- [Conventions](#conventions)
- [Known limits](#known-limits)

## Requirements

| Tool | Version |
|---|---|
| JDK | 17 (newer JDKs are not supported by AGP 8.7) |
| Android SDK | platform 35, build tools to match |
| Gradle | 8.11.1 through the wrapper (`./gradlew`), nothing to install |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 with the Compose compiler plugin |
| Device | Android 10 (API 29) or newer, portrait |

Point Gradle at your SDK with a `local.properties` file in the project root (it is gitignored):

```properties
sdk.dir=/path/to/Android/sdk
```

If your default `java` is not 17, set `JAVA_HOME` for each Gradle call, for example on macOS
with Homebrew:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
```

## Build and run

```bash
./gradlew assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press home on the device or emulator and choose Habitat. Android Studio works too: open
the project folder and run the `app` configuration.

To fake a location on an emulator (for the weather), `adb emu geo fix` stops applying after
boot. Use a test provider instead:

```bash
adb shell appops set com.android.shell android:mock_location allow
```

```bash
adb shell cmd location providers add-test-provider network
```

```bash
adb shell cmd location providers set-test-provider-location network --location 52.37,4.90
```

## Project layout

```
app/src/main/java/app/phonehome/
  MainActivity.kt        the single activity, registered as a HOME launcher
  HomeModel.kt           AndroidViewModel: state, preferences, every user action
  apps/Apps.kt           installed apps through LauncherApps, folders, categories
  data/
    Model.kt             serializable data classes (AppState and its documents)
    Game.kt              habit, points and quest rules (pure functions)
    Tasks.kt             agenda task scheduling rules (pure functions)
    Repository.kt        LocalRepository: state.json on the phone
    Seed.kt              empty state for new installs, schema migrations
    Sync.kt              optional Firestore mirror, Google sign-in
    SyncDocs.kt          AppState to Firestore documents and back (pure)
    Calendar.kt          reads the phone's calendars (CalendarContract)
    Sources.kt           AgendaEvent and the AgendaSource interface
    Weather.kt           Open-Meteo client, coarse location, geocoder, cache
  ui/
    Home.kt              the home screen: hero, habits card, tabs
    AgendaTab.kt         agenda rows, swipes, urgency colours
    QuestsTab.kt         balance, goals, queue, ideas
    AppsTab.kt           folders, letter strip, drag and drop, trash card
    HabitSheets.kt       habit window, new habit, morning question
    QuestSheets.kt       goal editor, cost picker
    TaskSheets.kt        task editor, all tasks
    Settings.kt          Settings screen
    Sheets.kt            shared bottom sheet pieces
    Components.kt        shared small composables
    Icons.kt             line icons drawn in code, habit and folder icon sets
    Theme.kt             LauncherTheme, the 26 themes, fonts, shapes
app/src/test/java/app/phonehome/   JVM unit tests
app/src/main/res/font/             bundled fonts (OFL, see licenses/)
laptop/index.html                  the optional web companion for the sync backend
firestore.rules.example            Firestore security rules to copy and fill in
firebase.json, .firebaserc         Firebase config for sync and hosting
data/seed.json                     made-up example data, used by tests only
docs/                              these guides and screenshots
mockups/, reference/               design mockups and the original web prototype
```

The package id is `app.phonehome` (the app's earlier name); the visible name is set by
`android:label` in `AndroidManifest.xml`.

## Architecture

```
          LauncherApps   CalendarContract   Open-Meteo   Firestore (optional)
               |                |               |              |
          AppsRepository  PhoneCalendarAgenda  WeatherRepository  Sync
               \                |               |              /
                \               |               |   LocalRepository (state.json)
                 \              |               |       /
                            HomeModel (AndroidViewModel)
                                        |
                              Compose UI (ui/*.kt)
```

- **One source of truth.** `LocalRepository` holds an `AppState` in a `StateFlow` and writes it
  to `state.json` in the app's files dir after every change (temp file then rename, one
  writer at a time). The UI always reads local state, so the launcher opens instantly and
  works offline.
- **Changes are functions.** Every action is `repo.update { s -> Game.something(s, ...) }`.
  `Game` and `Tasks` are pure functions on `AppState` that take `today` as a parameter, so they
  are easy to test and to port (the laptop page reimplements them in JavaScript).
- **Derived, never stored.** Points, balance, pace and urgency are computed from the data each
  time. There is no points counter to drift.
- **Per phone settings** (theme, folders, app placement, Quests on or off, weather app,
  temperature unit, the morning question's last day) live in `SharedPreferences`, not in
  `AppState`, so they do not sync.
- **Sync mirrors, it does not own.** When signed in, `Sync` uploads the difference between the
  state before and after each local change, and applies changes from Firestore listeners with
  `applyRemote` (which never uploads them back). Days merge key by key so two devices can log
  the same day. See the comment at the top of `Sync.kt` for the safety rules.
- **Theme** is a global `Active.theme` read through `Palette`, so every composable restyles
  when it changes.

## Data model

`AppState` (in `data/Model.kt`) has the same shape as the Firestore documents:

| Field | Type | Firestore path |
|---|---|---|
| `config` | `Config`: `habitSlots`, `schema`, `wake`, `sleep`, `dayStart` | `users/{uid}/meta/config` |
| `quests` | `Quest`: title, area, why, steps, weeks, xp, status (`queue`, `active`, `done`, `idea`), order, dates, `unlockCost` | `users/{uid}/quests/{id}` |
| `habits` | `Habit`: title, kind (`amount` or `tick`), status, target, quick, perDay, days, perWeek, times, icon, points, since | `users/{uid}/habits/{id}` |
| `days` | map of `YYYY-MM-DD` to `Day`: `vals`, `targets`, `pts`, `events` | `users/{uid}/days/{date}` |
| `unlocks` | `Unlock`: questId, cost, at | `users/{uid}/unlocks/{questId}` |
| `tasks` | `Task`: title, repeat, date, weekdays, every, monthDay, yearDay, time, next, doneAt | `users/{uid}/tasks/{id}` |

Each `Day` stores the target and points in force that day, so changing a habit never rewrites
history.

### Changing the model

1. Add the field with a default value, so old `state.json` files still decode
   (`Seed.json` ignores unknown keys).
2. If existing data needs rewriting, add a step to `Seed.migrate` and bump `Seed.LATEST`.
   Migrations run on every load and must be idempotent.
3. If the field syncs, update `SyncDocs` and its test, and `laptop/index.html` if the web
   page reads it.

## Game rules

All in `data/Game.kt` and `data/Tasks.kt`. The comments next to each rule say why it works the way it does.

- **Points**: each habit's `points` (default 5) per hit day, 10 per ticked step
  (`XP_STEP`), a goal's `xp` on completion plus 25% (`ON_TIME_BONUS`) when on time.
  Balance is earned minus the sum of `unlocks`.
- **Quests**: one `active` at a time; `start` sets `deadline = start + weeks * 7 - 1`;
  `complete` needs every step ticked; `extend` adds a week.
- **Habit day**: `Game.habitDay` shifts the calendar day back until `config.dayStart`.
  Quests, tasks and the agenda keep the calendar day.
- **Pace**: `Game.pace` spreads a daily habit's target across `wake` to `sleep` and returns
  on time, behind or late.
- **Morning question**: `Game.unfinished` lists yesterday's unfinished habits,
  `Game.finish` completes one.
- **Tasks**: `Tasks` computes each task's next date for every repeat kind, moves and completes.

## Tests

```bash
./gradlew testDebugUnitTest
```

| Test | Covers |
|---|---|
| `GameTest` | habits, targets, points, unlocks, quests, pace, weather parsing |
| `TasksTest` | every repeat kind, moves, late tasks |
| `NewUserTest` | a fresh install starts empty, goal editing and deleting, amount habits, the habit day, the morning question |
| `SyncDocsTest` | the AppState to Firestore round trip |
| `ThemeContrastTest` | WCAG contrast of every theme's text, muted text, accent text and buttons |

`data/seed.json` is added as a test resource by `app/build.gradle.kts`; it is never shipped in
the APK.

## Customising

### Rename the app

Change `android:label` in `app/src/main/AndroidManifest.xml`. Keep `applicationId` if you
want updates to install over existing installs; change it (in `app/build.gradle.kts`) if your
build should live next to someone else's.

### Add a theme

In `ui/Theme.kt`, inside `object Themes`:

```kotlin
val Lagoon = dark(
    "lagoon", "Lagoon", "Blue green water under a night sky.",
    bg = 0xFF0E1A22, deep = 0xFF09121A, text = 0xFFE2F1F4,
    accent = 0xFF2EC4B6, accentLight = 0xFF9BE7DF, second = 0xFFFF9F1C,
    card = 0xFF13303A, onAccent = 0xFF06201C,
)
```

Use `light(...)` for a pale ground. Optional parameters set the font (`Jakarta`,
`Montserrat` or a serif), `cornerMax` for square corners, and `gradient = false` for flat
accents. Then add it to `Themes.all` and run `testDebugUnitTest`: `ThemeContrastTest` fails
if any text colour is too faint to read on the ground. The `id` is what is saved in
preferences, so never change an existing one.

### Add a habit or folder icon

Icons are drawn in code in `ui/Icons.kt` as `ImageVector`s on a 24 by 24 grid. Draw the new
one next to the others, then add a `"key" to Icon` pair to `habitIcons` or `folderIcons`.
The key is what is stored, so never rename an existing one.

### Change defaults

| Default | Where |
|---|---|
| Habit points (5) | `Habit.points` in `Model.kt` |
| Quick amount (250 ml) | `Habit.quick` |
| Waking hours (07:00 to 23:00) | `Config.wake`, `Config.sleep` |
| New day starts (03:00) | `Config.dayStart` |
| Step points, on time bonus | `Game.XP_STEP`, `Game.ON_TIME_BONUS` |
| Weather refresh (30 min) | `WeatherRepository.refreshIfStale` |
| Goal areas | `Game.AREAS` (and the same list in `laptop/index.html`) |

### Another agenda source

`AgendaSource` in `data/Sources.kt` has one method, `eventsOn(date)`. `PhoneCalendarAgenda`
implements it with Android's calendar provider and `SampleAgenda` with fixed events for
previews. Implement it and swap it in `HomeModel`.

## Running your own sync backend

Sync is optional. The app as built points at the original owner's Firebase project, which
admits only their account, so everyone else simply runs without sync. To sync your own data between your phone and the laptop page:

1. Create a Firebase project. Enable **Authentication** with the Google provider and create a
   **Firestore** database.
2. Add an Android app to the project with your `applicationId`, and register your signing
   key's SHA-1 (debug and release) in the project settings. Get it with
   `./gradlew signingReport`.
3. Download `google-services.json` and replace `app/google-services.json`.
4. Copy the project's **Web client ID** (Authentication, Sign-in method, Google, Web SDK
   configuration) into `web_client_id` in `app/src/main/res/values/sync.xml`.
5. Copy `firestore.rules.example` to `firestore.rules` (gitignored) and put your email in it
   (or remove the email line to allow any verified Google account, each limited to its own
   `users/{uid}` folder).
6. Put your project id in `.firebaserc`. Add a web app to the Firebase project and paste its
   config into the `firebase.initializeApp({...})` call in `laptop/index.html`.
7. Deploy the rules and the laptop page:

```bash
firebase deploy --only firestore:rules,hosting
```

On first sign-in the phone copies its data to `state.before-sync.json`, and seeds the server
only if the server is empty. The free Spark plan is plenty for one person.

## Forking checklist

When you publish your own build, replace what belongs to the original owner:

- [ ] `app/google-services.json`, `values/sync.xml`, `.firebaserc`, your `firestore.rules`,
      the config in `laptop/index.html` (or delete sync entirely, see below)
- [ ] `applicationId` in `app/build.gradle.kts`, if your build must not replace theirs
- [ ] the Hoefel theme: modelled on a real company's brand; remove it from a build you
      distribute

**Removing sync completely**: delete `Sync.kt`, its use in `HomeModel` and the Laptop sync
section in `Settings.kt`, then remove the Firebase and credentials dependencies and the
`com.google.gms.google-services` plugin from the Gradle files and `google-services.json`.

## Release builds and signing

`app/build.gradle.kts` reads signing details from a file outside the repo:

```
~/.android/phone_home/signing.properties
```

```properties
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Create a key once:

```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias habitat
```

Then `./gradlew assembleRelease` writes a signed APK to
`app/build/outputs/apk/release/`. Without the properties file the release build is unsigned
and Android will not install it; use the debug build instead.

Keep the key and its passwords backed up. Android only installs an update signed with the same
key as the installed app; with a different key the app must be uninstalled first, which
deletes its data.

## Conventions

- Kotlin style as in the existing files: small pure rule objects, composables per screen,
  no dependency injection framework.
- Rules take `today` (and times) as parameters; never read the clock inside `Game` or `Tasks`.
- Comments explain why, and record decisions with their date when they came from the owner.
- No em dashes anywhere (code, comments, UI text, docs).
- Run `./gradlew testDebugUnitTest` before every commit.

## Known limits

- English interface only.
- Amounts in ml only.
- Portrait only.
- No widgets, no notification badges, no app search beyond the letter row.
- The laptop page does not show agenda tasks yet.
- Sync is per account and needs your own Firebase project for anyone but the original owner.
