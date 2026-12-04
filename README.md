# AliasGame

A party word game for Android: one player explains a word, their team guesses it before the timer runs out.

[![Android CI](https://github.com/QHailrakeQ/aliasgame/actions/workflows/android.yml/badge.svg)](https://github.com/QHailrakeQ/aliasgame/actions/workflows/android.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Compose_BOM-2026.12-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-24-3DDC84?logo=android&logoColor=white)
![targetSdk](https://img.shields.io/badge/targetSdk-36-3DDC84?logo=android&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

## Demo

<p align="center">
  <img src="docs/gameplay-timer-screen.jpg" alt="A word card with the turn timer, skip, pause and got-it controls" width="200">
  <img src="docs/team-names-screen.jpg" alt="Game setup with random team names" width="200">
  <img src="docs/categories-screen.jpg" alt="Word categories with word counts and the mixed category" width="200">
  <img src="docs/statistics-screen.jpg" alt="Statistics with the most skipped words" width="200">
</p>

<!--
  Gameplay GIF (docs/gameplay.gif), about 10-15 seconds of one turn:
  1. Record on a device or emulator:   adb shell screenrecord --time-limit 15 /sdcard/gameplay.mp4
  2. Copy it to the computer:          adb pull /sdcard/gameplay.mp4
  3. Convert it (ffmpeg):              ffmpeg -i gameplay.mp4 -vf "fps=12,scale=320:-1:flags=lanczos" -loop 0 docs/gameplay.gif
  4. Keep the file under ~5 MB, then uncomment the line below.
-->
<!-- <p align="center"><img src="docs/gameplay.gif" alt="One turn of AliasGame" width="280"></p> -->

## Download

APKs are published on the [Releases page](https://github.com/QHailrakeQ/aliasgame/releases).

<!--
<a href="https://play.google.com/store/apps/details?id=com.aliasgame.app">
  <img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="80">
</a>
-->

## Features

**Setup**
- Round time (10–120 s) and target score (10–100 points).
- Two or more teams with random funny names (50 per language); each name can be cleared or rerolled.
- Four languages for the interface, the words and the team names: English, Ukrainian, Russian, German.
- Four difficulty categories with about 400 words each, a **Mixed** category with all of them, and three **themes**: Cinema, Coffee shop, Welding & NDT.

**Playing**
- Swipe the card or tap the buttons to mark a word as guessed or skipped.
- Pause at any time; the turn also pauses when the app goes to the background.
- When the time runs out, the last word can go to any team or to nobody.
- Review and correct the results of a turn before the next team plays.
- Fair finish: every team plays the same number of turns; teams tied at the top win together.

**Around the game**
- An interrupted game, even one killed by the system, continues where it stopped.
- Statistics: the 20 most skipped words per language.
- Three visual styles (Classic, Neon pink, Neon violet), sound effects and haptic feedback.

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose (BOM 2026.12), Material 3, edge-to-edge |
| Architecture | Clean Architecture layers in one Gradle module, MVVM |
| Dependency injection | Hilt 2.60 with KSP |
| Concurrency | Kotlin Coroutines and Flow, `kotlin.time` monotonic clock |
| Persistence | DataStore Preferences, kotlinx.serialization |
| Navigation | Navigation Compose |
| Localization | Android resources, AppCompat per-app languages |
| Build | Gradle 9.9, AGP 9.5, version catalog, R8 for release |
| Testing | JUnit 4, kotlinx-coroutines-test, Compose UI tests, AndroidX Test Orchestrator |
| CI/CD | GitHub Actions, Dependabot |

## Architecture

One `:app` module, split into three layers by package:

- **presentation** – Compose screens and ViewModels. Each ViewModel exposes one immutable UI state (`StateFlow`) and one-off effects (`Channel`).
- **domain** – models, repository interfaces, the framework-free `GameEngine`, and pure rule objects (`WordStatistics`, `TeamNames`).
- **data** – repository implementations: DataStore for settings, the game session and word statistics; JSON assets for the word packs.

**Use cases:** a use case exists only when it adds domain logic; otherwise a ViewModel calls the repository interface directly. Today that is `GetWordsUseCase`, which treats an empty word pack as an error and is used by every screen that loads words.

### Game state machine

A game is always in exactly one `GamePhase`. `GameEngine` owns every transition and rejects commands that are not allowed in the current phase, so double taps or late events cannot break the game.

```mermaid
stateDiagram-v2
    [*] --> READY_TO_START
    READY_TO_START --> RUNNING: start turn
    RUNNING --> PAUSED: pause / app in background
    PAUSED --> RUNNING: resume
    RUNNING --> LAST_WORD: time runs out
    LAST_WORD --> ROUND_REVIEW: decide last word
    LAST_WORD --> FINISHED: decide last word, target reached
    ROUND_REVIEW --> READY_TO_START: next round
    ROUND_REVIEW --> FINISHED: correction completes the win
```

### Turn timer

- `GameEngine` keeps the remaining time in **milliseconds** and never reads a clock. The ViewModel tells it how much time passed (`advanceTime(elapsedMillis)`).
- `GameViewModel` measures that time with an injected `kotlin.time.TimeSource`. The app uses `TimeSource.Monotonic`: unlike the wall clock, it never jumps when the user or the network changes the device time.
- Before every command (pause, answer, going to the background) the time since the last tick is counted first. A pause therefore keeps the exact remaining time, and pressing pause and resume quickly cannot stop the countdown.
- The tick loop wakes up when the displayed second changes, not after a fixed `delay(1000)`. Late wake-ups do not add up to drift, and the countdown sounds play once per second.
- In tests the clock is the virtual time of the coroutine test scheduler, so a full 60-second turn runs in milliseconds and the results are exact.

### Session persistence

- The setup screen starts a game by saving a fresh session; the game screen always loads its engine from the saved session. Starting a game and restoring one after process death use the same code path.
- The session is a JSON snapshot in DataStore, saved on game events (start, answer, pause, background, time-out, last word, corrections, next round) and not on every tick.
- A turn that was running when the process died is restored **paused** with its saved remaining time.
- The snapshot format is backward compatible: it stores the time in milliseconds and in whole seconds, so sessions saved by older versions still restore (codec tests cover this).
- Android backup keeps the settings and statistics but not the game in progress.

### Word packs and styles

- One JSON asset per language with the four difficulty packs; the Mixed category is built from them at runtime.
- Themes are plain JSON word lists in `assets/themes/<language>/`, discovered at runtime. A unit test checks that every language offers the same themes.
- The visual styles are palettes provided through a `CompositionLocal`; the neon styles add the Monoton and Russo One fonts (SIL Open Font License, see `assets/licenses`).

## Testing

**150 unit tests** (`app/src/test`, JVM):

- `GameEngine`: scoring, turn rotation, fair play, draws, the last word, corrections, every phase transition and rejected commands.
- `GameViewModel`: the countdown with a virtual clock (pause/resume without gaining time, no drift over a full turn, exactly one time-out), event-based saving, restoring after process death, sounds, statistics.
- Other ViewModels and `GetWordsUseCase`: setup validation, team names, language switching, settings, statistics.
- Data layer: parsing and validating every bundled word pack and theme, the session and statistics codecs, migration of older session formats.

**10 UI tests** (`app/src/androidTest`, Compose): smoke tests through all screens, overlays that block the controls underneath, pausing when the app goes to the background, switching the language. Each test runs in a fresh process with cleared app data (Test Orchestrator).

```bash
./gradlew lintDebug testDebugUnitTest      # lint and unit tests
./gradlew connectedDebugAndroidTest        # UI tests, needs an emulator or a device
```

## CI/CD

- **Android CI** (`.github/workflows/android.yml`) runs on pull requests and pushes. Two jobs run in parallel:
  - *Lint, unit tests and build*: `lintDebug`, `testDebugUnitTest`, `assembleDebug` and the R8-minified `assembleRelease`.
  - *UI tests*: `connectedDebugAndroidTest` on a KVM-accelerated API 29 emulator.

  `main` is protected: a pull request can only be merged when both jobs pass.
- **Release** (`.github/workflows/release.yml`) runs when a version tag is pushed. It runs lint and unit tests, builds a signed APK and App Bundle, and publishes a GitHub Release with both files and the R8 mapping file.
- **Dependabot** proposes weekly updates for Gradle dependencies and GitHub Actions.

```bash
git tag v1.2 && git push origin v1.2
```

### Release signing

The release workflow needs these repository secrets and stops with an error that names any missing one:

| Secret | Content |
|---|---|
| `KEYSTORE_BASE64` | The upload keystore (`.jks`), base64-encoded |
| `KEYSTORE_PASSWORD` | Password of the keystore |
| `KEY_ALIAS` | Alias of the upload key |
| `KEY_PASSWORD` | Password of the upload key |

Locally, copy `keystore.properties.example` to `keystore.properties` (git-ignored) and fill it in. Without a key, `assembleRelease` signs with the debug key, so the minified build can still be installed and tested, but that APK cannot be uploaded to Google Play.

## Getting started

Requirements:
- Android Studio Rabbit 2 (2026.2.2) or newer, the first version that supports AGP 9.5
- JDK 17 or newer (Android Studio's bundled JDK works)
- Android SDK Platform 37.1 (Android Studio offers to install it on sync)

```bash
git clone https://github.com/QHailrakeQ/aliasgame.git
cd aliasgame
./gradlew installDebug          # or open the project in Android Studio and run "app"
```

## Roadmap

- [ ] "Continue game" on the home screen for a saved session.
- [ ] Match history and per-word statistics in Room.
- [ ] Download word packs from a server with an offline cache in Room.
- [ ] Localized error messages and plural forms for scores.
- [ ] Screenshots and a gameplay GIF of the neon styles.

## License and author

Released under the [MIT License](LICENSE).

**Volodymyr Pohorelenko** – Android Developer, Germany
[GitHub](https://github.com/QHailrakeQ)
