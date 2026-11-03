# Vyvyan 🏸

A badminton training planner for Android with a cute Pokémon-sticker look, built with Material Design 3.

- 📅 **Calendar:** a big month view showing the drills planned for each day
- 📝 **Day planner:** add, order and edit the drills for any day, and assign trainees
- ✅ **Attendance:** after a session, the trainer ticks each trainee who trained
- 👤 **Trainees:** a profile for each player, with a sticker avatar they pick themselves
- 🔥 **Progress:** each trainee's streak calendar, stats and training history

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

## Useful commands

```bash
./gradlew assembleDebug              # build the APK
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # UI tests on a device
./gradlew lint                       # lint checks
```

## Assets

- `assets/` holds the original design reference: the "Poketober 2026" sticker calendar and its stickers.
- The optimized copies the app uses live in `app/src/main/res/drawable-nodpi/`.
- [assets/STICKERS.md](assets/STICKERS.md) lists which file is which.

The sticker art is fan art by **Yellowdog**, and Pokémon is a trademark of Nintendo / Game Freak / The
Pokémon Company. This project is for personal use. Replace the art before any public release.
