# Vyvyan 🏸

A badminton training planner for Android with a cute Pokémon-sticker look, built with Material Design 3.

- 📅 **Calendar:** a big month view showing the drills planned for each day, and copying one week's plan onto the next
- 🏷️ **Drills:** a library with tags for skill, level and format, grouped by level
- 📝 **Day planner:** add, drag to order and edit the drills for any day, and assign trainees
- ✅ **Attendance:** after a session, the trainer ticks each trainee who trained
- 👤 **Trainees:** a profile for each player, with a sticker avatar they pick themselves
- ⚙️ **Settings:** English or Tiếng Việt, and light or dark, or follow the phone for both
- 🏅 **Badges:** earned by total training time, from First Serve to Shuttle Demon at 300 hours
- 🔥 **Progress:** each trainee's next session, coach's note, time on each skill, streak calendar, a year of training days, stats and training history

> Status: early development (MVP). See [CLAUDE.md](CLAUDE.md) for the full spec and conventions.

## Tech

Kotlin · Jetpack Compose · Material 3 · Room · Hilt · Navigation Compose

## Setup

1. Install [Android Studio](https://developer.android.com/studio) (it includes the Android SDK and a JDK).
2. Open this folder in Android Studio and let Gradle sync.
3. Start an emulator (Device Manager), or connect an Android phone with USB debugging enabled.
4. Run the app from Android Studio, or from the terminal:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew installDebug
```

## Install on your phone (release APK)

1. Get the latest `vyvyan-<version>.apk` from `~/Documents/Vyvyan-releases/`.
2. Copy it to the phone (Google Drive, email to yourself, or USB cable) and open it on the phone.
3. When Android asks, allow the app you opened it with (Files, Drive, Gmail…) to **install unknown apps**,
   then tap **Install**. Google Play Protect may warn that the app is unknown. Choose "Install anyway".
4. Updating: install the newer APK the same way, **over** the existing app. Your data is kept.
   Never uninstall first, because uninstalling deletes all training history.

Alternatively, with USB debugging on: `adb install -r ~/Documents/Vyvyan-releases/vyvyan-<version>.apk`.

The signing key lives in `~/Documents/Vyvyan-release-key/`. **Back it up.** Without it, future
versions can't be installed over the current one.

## Useful commands

```bash
./gradlew assembleDebug              # build the APK
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # UI tests on a device
./gradlew lint                       # lint checks
```

## Project layout

```
app/src/main/java/com/vyvyan/badminton/
  MainActivity.kt            entry point (edge-to-edge, theme)
  navigation/                bottom-nav tabs
  ui/VyvyanApp.kt            app shell: bottom nav + screens
  ui/theme/                  colours (from the calendar art), Nunito type, theme
  ui/components/             StickerAvatar, TrainerAvatar, VyvyanTopBar, EmptyState, Stickers
  ui/calendar|day|drills|trainees|profile/  one folder per screen
```

## Working with Claude Code

- [CLAUDE.md](CLAUDE.md) holds the spec and conventions. [LESSONS.md](LESSONS.md) is a running log of
  mistakes and fixes, so future sessions don't repeat them.
- Builds and tests run in the `android-test-runner` subagent (Haiku). A hook in `.claude/settings.json`
  blocks Gradle build/test runs in the main session, so long logs stay out of the conversation.

## Assets

- `assets/` holds the original design reference: the "Poketober 2026" sticker calendar and its stickers.
- The optimized copies the app uses live in `app/src/main/res/drawable-nodpi/`.
- [assets/STICKERS.md](assets/STICKERS.md) lists which file is which.

The sticker art is fan art by **Yellowdog**, and Pokémon is a trademark of Nintendo / Game Freak / The
Pokémon Company. This project is for personal use. Replace the art before any public release.
