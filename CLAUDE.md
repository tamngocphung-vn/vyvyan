# CLAUDE.md

Instructions for Claude Code working in this repository. Read this fully before making changes.

## Project

An **Android badminton training app** with a cute **Pokémon sticker theme** built on **Material Design 3**.

- There is **one trainer**: the person using the app (the coach). No login, no trainer profile.
  The trainer's avatar is always `mascot_dragonite.webp`, the silly Dragonite doodle.
- There are **many trainees**. Each has a profile with a sticker avatar.
- The trainer plans drills on a calendar, assigns trainees to days, and after a session **ticks each
  trainee who trained**. Ticked sessions build the trainee's history and streaks.
- Trainees can open their own profile on the same device to see their progress.

App name: **Vyvyan** (`app_name` in `strings.xml`; never hard-code it).

The app will grow over time. Build the MVP below cleanly, and don't build future features early.

## Tech stack (confirmed)

| Concern        | Choice                                                         |
|----------------|----------------------------------------------------------------|
| Language       | Kotlin (latest stable 2.x)                                     |
| UI             | Jetpack Compose + **Material 3** (`androidx.compose.material3`) |
| Navigation     | Navigation Compose, single `Activity`                           |
| Architecture   | MVVM: `ViewModel` + `StateFlow` UI state, repository layer      |
| Persistence    | Room (local, offline-only for MVP)                              |
| DI             | Hilt                                                            |
| Dates          | `java.time` (`LocalDate`); inject a `Clock` for "today"         |
| Video          | Media3 1.11.1: `media3-exoplayer`, `media3-ui-compose` (added 2026-11-07 for clips) |
| Images         | Bundled WebP drawables in `res/drawable-nodpi/`                 |
| Icons          | Material Symbols **Rounded** as vector drawables in `res/drawable/ic_*.xml` (outlined + `_filled`); no icon library |
| Font           | Nunito variable font, bundled in `res/font/nunito.ttf` (OFL; licence in `assets/fonts/`) |
| Build          | Gradle 9.8 wrapper, AGP 9.5 (built-in Kotlin, so no `kotlin-android` plugin), Kotlin DSL + version catalog |
| Min / target   | minSdk 26, compile/target 37                                    |

Versions in use: Room 2.8.5 (with the Room Gradle plugin for schema export), Hilt 2.60.1, KSP 2.3.13.
Room 3.x exists but isn't used yet. Moving to it would be a deliberate migration.

Package name: `com.vyvyan.badminton`.

Ask before adding any dependency not listed here.

## Environment

- Android Studio is installed. Use its bundled JDK for command-line builds:
  `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`
- Android SDK: `~/Library/Android/sdk` (goes in `local.properties`, which is git-ignored).

## Before you start

1. Read `LESSONS.md`: past mistakes and the rules that came out of them.
2. Use the installed agent skills (`.claude/skills/`, start with `using-agent-skills`) whenever
   they apply, e.g. `incremental-implementation` for building and `frontend-ui-engineering` for any UI.
3. When something goes wrong, a check catches a mistake, or the user corrects you, add a rule to
   `LESSONS.md` before finishing the task. Keep it compact: one bullet per rule, grouped by topic, and delete rules
   that moved into this file or can't happen again.

## Builds and tests run in a subagent

All Gradle build/test/lint/install runs go through the **`android-test-runner`** subagent
(`.claude/agents/android-test-runner.md`, Haiku), so long Gradle logs stay out of the main conversation.
- A PreToolUse hook (`.claude/hooks/gradle-guard.sh`) denies those Gradle tasks in the main session.
  Subagent calls are allowed.
- `connectedDebugAndroidTest` uninstalls the app when it finishes, which wipes the emulator's app data.
  Load sample data after it, not before.
- Tell the subagent which tasks to run. For on-device checks, give it a screenshot path in the
  session scratchpad.
- Non-build Gradle commands (e.g. `./gradlew --version`, `wrapper`) may run directly.

## Sample data on the emulator

The calendar, Day Detail and profile need data to check visually. `tools/sample_data.py` adds sample
trainees, plans and one completed session to a copy of the app database. Run these from the main
session with plain `adb` (no Gradle involved). Avoid `rm`: a safety check blocks it inside `sh -c`.

```bash
A=$HOME/Library/Android/sdk/platform-tools/adb; P=com.vyvyan.badminton; DB=<scratchpad>/db-<n>; mkdir -p $DB
$A shell pm clear $P; $A shell am start -n $P/.MainActivity   # then open the Trainees tab so the DB is created
$A shell am force-stop $P
for f in vyvyan.db vyvyan.db-wal vyvyan.db-shm; do $A exec-out run-as $P cat databases/$f > $DB/$f; done
python3 -I tools/sample_data.py $DB/vyvyan.db $($A shell date +%F | tr -d '\r')
$A push $DB/vyvyan.db /data/local/tmp/vyvyan.db && $A shell chmod 644 /data/local/tmp/vyvyan.db
$A shell run-as $P sh -c "'cat /data/local/tmp/vyvyan.db > databases/vyvyan.db; : > databases/vyvyan.db-wal; : > databases/vyvyan.db-shm'"
```

## Release builds

- Signing key: `~/Documents/Vyvyan-release-key/vyvyan-release.jks` (alias `vyvyan`). Passwords are in
  `keystore.properties` at the repo root (git-ignored; a backup copy sits next to the key). **Never commit,
  print or regenerate the key.** Every update must be signed with this same key, or Android refuses to
  update and the user would have to uninstall, which wipes their training history.
- Build with the runner (task `assembleRelease`). Output: `app/build/outputs/apk/release/app-release.apk`.
  Copy it to `~/Documents/Vyvyan-releases/vyvyan-<versionName>.apk`.
- Bump `versionCode` (+1) and `versionName` for every release given to the user; Android won't install
  an APK with a lower or equal versionCode over an existing one.
- Before handing over a release that changes the database, test the real upgrade on the emulator: install the
  previous APK from `~/Documents/Vyvyan-releases/`, create data by tapping through the app (release builds
  block `run-as`, so sample data can't be injected), run `adb install -r` with the new APK, and check the
  data. Run device tests before this, because they uninstall the app.
- R8 shrinking is off (`isMinifyEnabled = false`). Turning it on needs a full on-device test of the release build.
- Debug and release builds share the package name, so they can't be installed side by side. Switching
  between them on a device means uninstalling first, which clears that device's data.

## Commands

```bash
./gradlew assembleDebug              # build debug APK
./gradlew installDebug               # install on connected device/emulator
./gradlew testDebugUnitTest          # JVM unit tests
./gradlew connectedDebugAndroidTest  # instrumented/UI tests (needs device)
./gradlew lint                       # Android lint
```

A change isn't done until `assembleDebug` and `testDebugUnitTest` pass.

## MVP screens

Bottom navigation with five tabs: **Calendar**, **Drills**, **Trainees**, **Technique** (added 2026-11-07), **Tactics**
(added 2026-11-19). Five is the most the bar should hold: a new top-level area needs a decision about what moves.

**Settings** (gear icon on the Calendar; added 2026-11-05): Appearance and Language, each with Follow phone as the
default. `SettingsScreen` + `SettingsViewModel`, route `settings`. The two choices are this device's preferences
in `SharedPreferences` (`SharedPrefsSettingsRepository`), not Room: `MainActivity.attachBaseContext` needs the
language before the first screen and before Hilt. No AppCompat. `withAppLanguage()` applies the language and
keeps the phone's region, so the week still starts on the phone's day. Changing the language reopens the app in a
new task on the Calendar, because ViewModels outlive `recreate()` and keep the old first day of the week.

### 1. Calendar (home tab)
- A large month grid filling most of the screen. Swipe or use arrows to change month, plus a "Today" button.
- Each day cell shows the day number, up to 2 drill names as compact chips, and `+N` if there are more.
- Small avatar dots for the trainees assigned that day.
- Today is highlighted, past days are slightly muted, and future days look normal.
- Tapping a day opens **Day Detail** (route `day/{epochDay}`).
- Built in part 5: `CalendarScreen` + `CalendarViewModel` (visible month, `calendarDays()` maps plans to
  cells). The shared `MonthGrid(month, firstDayOfWeek) { date -> cell }` and `monthGridDates()` live in
  `ui/components`, shared with the profile streak calendar. Weeks start on the locale's first day. The
  "Today" button shows only away from the current month. Swipe changes the month. Each cell has one
  combined accessibility description. Avatar row: up to 3 stickers, or 2 plus "+N".
- **Copy a week's plan** (copy icon in the top bar): a sheet offers "Last week → this week" and "This week →
  next week". `CopyWeekUseCase` copies each day's drills (minutes, reps, notes, order) and assigned trainees.
  Only today and later days change. Trained and Excused marks aren't copied, a day that already has marks is
  left alone, deleted drills are skipped, and a day with nothing to copy keeps its plan. If the week already
  has plans on those days, a dialog asks: Replace, Keep (fill only the empty days) or Cancel. All in one
  transaction (`PlanRepository.replaceDays`).

### Technique tab (clip library with drawing; no AI yet)
Built 2026-11-07: `TechniqueScreen` + `TechniqueViewModel`, route `technique`. A **library** of clips that belong to
no trainee (user, 2026-11-18; DB version 7 dropped `clip.traineeId` and kept every clip). Newest first, with filter
chips for the shot (tap the selected one again to clear it), and a line with the count and size ("only on this
phone"). The "Add clip" button opens the system photo picker (no storage permission), then a sheet asks the shot
(`ClipShot`: Smash, Stick smash, Clear; the coach picks it, it's never guessed; a shot filter that's on chooses it)
and the date. The trainee card has no clip shortcut (user, 2026-11-07).
Details of the clips themselves:
- The video is copied into `noBackupFilesDir/clips` (`ClipFiles`), because auto-backup has a size limit that big
  videos could push the app over. Rows show a thumbnail, the shot, the date and length, and say "Hit not marked"
  until it is.
- `ClipScreen` (route `clip/{clipId}`) plays the clip muted, with 1×, ½× and ¼× speed, frame steps and a scrubber.
  The coach marks the moment of the hit, can correct the shot and can delete the clip.
- **Drawing on a clip** (user, 2026-11-19): the Draw icon in the top bar (Done while drawing) pauses the video and shows the tools Pen, Arrow, Circle (drag from
  the centre out) and Angle (tap 3 points with the joint second; with the Angle tool its points can be dragged), plus
  Undo and Clear (asks first) for the frame shown. Marks are one yellow with a dark edge, so they show on any video.
  The angle's degrees are measured on the real picture (`Sketch.Angle.degrees(aspect)`, since `VideoPoint` stretches
  both sides to 0..1). Marks belong to one frame (`clip_drawing` table, DB version 10, one row per moment, text from
  `SketchCodec`) and show while paused within half a frame of it. Playing stops on each drawn frame so the coach can
  explain; Play again goes on. Dots under the scrubber show where drawings are. Saved at once, like the hit mark.
- Comparing two clips side by side was removed on 2026-11-18 (user: not needed). Don't bring it back unasked.
- Media3 1.11.1 (`media3-exoplayer`, `media3-ui-compose`), approved by the user on 2026-11-07. The player tries the
  emulator's `goldfish` decoder last, because it fails on the first data it's given there. Deleting a trainee
  leaves the clips alone. Clips aren't in any backup.

### Tactics tab (tactics board; user, 2026-11-19)
A board for showing trainees tactics, like "they clear: one smashes, the partner covers the net". No statistics. Plays
belong to no trainee, and there are no trainee stickers on the dots (user: a distraction).
- `TacticsScreen` + `TacticsViewModel` (route `tactics`): saved plays, most recently saved first, each with a small
  picture of its first frame, the mode and the number of frames. "New play" opens the board.
- `TacticBoardScreen` + `TacticBoardViewModel` (route `tactics/board?playId=`, 0 for new): the full court (both halves),
  upright in portrait with our side at the bottom, on its side in landscape with our side on the left (`CourtBoard`).
  - Singles (A vs X) or Doubles (A, B vs X, Y). Our team is coral, opponents teal, and every dot has a letter, so
    colour isn't the only cue. The board is a dark court in both themes (`VyvyanTheme.extraColors.board`).
  - Tools: **Move** drags players and the shuttle; **Arrow** draws from a dot (user, 2026-11-19): from a player it's
    a run (white, dashed), from the shuttle a shot (gold, solid). A drag from empty court draws nothing, and each dot
    keeps one arrow per frame (a new one replaces it), so "+" always knows where every dot goes. When the shuttle sits
    on a player, a drag from its centre is a shot and one from the player's edge a run. An arrow belongs to the dot it
    starts on exactly: moving the dot moves the arrow's start, and its end keeps pointing at the same spot. Older loose
    arrows stay until undone and move nothing. Undo removes the frame's last arrow.
  - **Formations** (`domain/TacticBoard.kt`): Serve and receive, Attack (front and back), Defence (side by side), and
    for singles Serve and receive and Base position. Reset puts the frame back to the last formation chosen.
  - **Frames**: a play is a list of frames. (Each frame had an optional note until 2026-11-19; the user removed it to
    save space, since they explain out loud. The `caption` column stays, unused.) "+" adds a frame after the selected one, starting
    where its arrows lead (`continued()`). **Play** holds each frame for 0.9 s with its arrows, then moves to the
    next over 1.5 s with the arrows hidden: the shuttle flies first and fast, and the players start a moment later
    (user, 2026-11-19: like a rally, players react after the hit; `playedTowards()`). Play starts from the frame shown, so
    Stop, talk, Play goes on from there; from the last frame it starts over at frame 1.
  - Switching Singles/Doubles with more than one frame asks first, because the frames are replaced by one starting
    frame. Changes stay on the board until Save. A new play asks for its name on the first save. Closing with unsaved
    changes asks Discard / Keep editing.
  - Top bar: Focus, Save, and a ⋮ menu with Rename, and for a saved play **Duplicate** and Delete (moved there on
    2026-11-19 so the name has room). **Duplicate** (user, 2026-11-19, to make a slightly different play quickly) saves
    the play as shown, unsaved edits included, as a new play "<name> (copy)" and goes on editing the copy; the original
    stays as last saved. The name dialog opens straight away, since a long name hides "(copy)"; Cancel keeps it.
  - **Focus** (user, 2026-11-19, for talking a play through): a full-screen icon in the top bar hides the top bar and
    every control. What's left is the court as large as it fits and one strip: leave focus, previous
    and next frame, "Frame 2 of 3", Play. Dragging dots still works there (move tool) and counts as an edit to save.
    Back leaves focus first. Saved plays still open in the full editor, because the coach edits more than shows.

### 2. Day Detail (where drills are entered for a day)
Built in part 6: `DayScreen` + `DayViewModel` + `DaySheets.kt` (`AddDrillSheet`, `AssignSheet`,
`EditPlannedDrillSheet`). Drill rows show a number, name, category · dosage · notes, and a drag handle.
`DrillDragState` handles the drag: no library, the order is written once on drop, and the list scrolls when
the row is held near an edge. Screen readers get "move up/down" actions on the row (`DayViewModel.moveDrill`).
Tapping a row edits minutes, reps and notes, or removes it. Assigned trainees get **Trained** (gold) and
**Excused** chips. Tapping the selected chip again un-marks it. Unchecking a marked trainee in the assign
sheet asks for confirmation first.
- Header with the full date.
- **Drills section:** an ordered list of the day's drills. Add (pick from the library or create one inline),
  remove, and reorder (drag or up/down buttons). Per-day fields: sets/reps or duration, and notes.
- **Trainees section:** assign or unassign trainees for this day.
- **Attendance:** each assigned trainee has a "Trained ✓" checkbox that the trainer ticks.
  - Enabled only when the date is **today or in the past**.
  - Disabled for future dates, with a short hint ("Can be ticked on or after the session day").

### 3. Drills library (tab)
- A list of reusable drills: name, tags, default duration/reps, description.
- Create, edit, delete. **Tags (fixed list, decided by the user on 2026-11-04):**
  - Skill, one or more, required: Serve, Clear, Drive, Drop shot, Smash, Net play, Defense, Footwork, Fitness,
    Game play. In code this is `DrillCategory`: `Drill.category` is the first ticked (shown on planned days and
    in history) and `otherSkills` holds the rest.
  - Level, at most one, optional: Beginner, Intermediate, Advanced. Same `Level` enum as trainees.
  - Format, any, optional: Solo, Doubles.
- The list has sections by level, then "No level yet" for drills without one. Rows show their tags.
- Built in part 3: list (`DrillsScreen`), with a full-screen editor
  (`DrillEditorScreen`, route `drills/edit?drillId=`, where 0 means new). The bottom bar hides on the editor.
  Delete asks for confirmation and explains that past days and history keep the drill. Changing the skills of a
  drill with past sessions asks whether to correct those sessions too (see "The past is immutable").

### Seed data (first launch)
`SeedDatabaseCallback` runs once, when the database is created: 5 drills (Drive, Clear, Drop shot, Smash,
Net kill; 10 min each) and one trainee, **Vivian** (Eevee avatar). Users can edit or delete them. It only
runs on a fresh install, and never re-adds anything.

### 4. Trainees list + Add/Edit Trainee
- Trainee cards showing avatar sticker, name, and current streak.
- "Add trainee" FAB opens a form: name (required), nickname, birth year (optional), level
  (Beginner / Intermediate / Advanced), dominant hand, and **avatar** (grid picker of all stickers).
- The trainee's avatar can be changed later from their profile (tap the avatar).
- Built in part 4: `TraineesScreen` (rows with sticker, name, nickname · level · born year, and a gold
  🔥 `StreakBadge` when the current streak is above 0) and `TraineeEditorScreen` (route
  `trainees/edit?traineeId=`). New trainees start with the first sticker no one uses yet.
  `AvatarPickerSheet` (in `ui/components`) is a reusable bottom-sheet grid. The pencil on the profile opens the editor.
- **Quick view** (user, 2026-11-19, for when the list grows): tapping a trainee opens `TraineeQuickViewSheet`, a bottom
  sheet with the sticker and name, the coach's note (left out when there is none), and "Last completed session · Nov 17"
  with each drill's minutes ("—" when it has none; "No completed sessions yet" before the first). One button,
  "Details", opens the trainee card. Read-only: nothing is edited in the sheet.

### 5. Trainee Profile (also the trainee's own progress view)
- Header: large avatar sticker (tap to change), name, level.
- **Coach's note:** one free-text note per trainee on what to improve or what's going well (added
  2026-11-04). Tap the card to edit it in a bottom sheet. Closing the sheet in any way saves the text, and
  clearing the text removes the note. `trainee.coachNote` (DB version 3) isn't on the Add/Edit form, so
  `TraineeEditorViewModel` carries it through a save. Trainees may read it (user, 2026-11-04), so it stays
  on their progress page when the trainee role arrives; only editing it is trainer-only.
- **Next session:** a card saying "Your next training session is on Friday, November 6" (or "is today"). It
  shows the soonest day the coach assigned this trainee that's still to come, today included until it's marked
  Trained or Excused. With nothing planned there's no card. Day and month follow the phone's language settings.
- **Stats:** current streak 🔥 and best streak 🏆 (counted in sessions, not days). All-time completed sessions sit
  under the total in the Training time card.
- **Badges** (user, 2026-11-06): earned by total training time, shown on the trainee card. Only earned badges
  show, with no greyed-out ones and no "next milestone", because other kinds of badges are planned. Tapping one
  opens its details: name, how it was earned and the date. `domain/Badges.kt` works them out from the session
  snapshots and nothing is stored, so unticking a session can take a badge back. Time counts once per drill,
  the same as total time. Vietnamese names are silly on purpose.
  Ticking Trained on Day Detail celebrates any badge it earns: a dialog with the badge bouncing in, naming the
  trainee (`BadgeCelebrationDialog`). Several badges from one tick come one at a time. Unticking takes the badge
  back without a message, and earning it again celebrates again.
  | Badge | Needs | Vietnamese | Art from `assets/badges/split/` |
  |---|---|---|---|
  | First Serve | 1 session (0 h) | Cú giao đầu đời | `set3_01` |
  | Court Explorer | 20 h | Thánh đi lạc trên sân | `set3_04` |
  | Shuttle Hunter | 50 h | Thợ săn cầu lông | `set3_02` |
  | Rally Ranger | 100 h | Kiểm lâm sân cầu | `set3_07` |
  | Court Conqueror | 200 h | Địa chủ sân cầu | `set3_05` |
  | Shuttle Demon | 300 h | Quỷ vương cầu lông | `set3_12` |
  The art looks like official Pokémon gym badges, fine for now because the app is personal use only (user,
  2026-11-06). Replace it, along with the stickers, before any public release.
- **Training time** (one card since 2026-11-18, at the user's request; it replaced the Progress ring and the separate
  "Time on each skill" card, which showed the same totals twice): total time and completed sessions on top, then one
  bar per skill, biggest first, on one shared scale (not percentages of the total). Tapping a skill lists the time on
  each of its drills; all are folded at first. Skills without time fold into one row, "No recorded time in N skills".
  An info button by the title explains the counting. `domain/TrainingProgress.kt` works from the session snapshots.
  A drill's full minutes count for each of its skills, once for the total. Sessions before DB version 5 saved
  only the first skill and stay counted under it. Drills without minutes add no time, and a line says how many.
  Bar colours mean rank (most, second, third, then grey), not a fixed skill: there are too many skills to tell
  apart by colour, and each one is named above its bar. Chart colours are in `VyvyanTheme.extraColors`,
  checked for colour blindness and contrast, because the M3 roles fail that check for filled shapes.
  Skill ratings were suggested and postponed (2026-11-18).
- **Training days:** a year grid like a contribution chart, below the streak calendar. A gold square for each
  trained day, darker for longer sessions (steps of 30 min), an outline on today. It scrolls sideways and opens
  on the current week. Arrows change the year when older sessions exist. No new dependency: `Canvas` only.
- **Clips** live in the **Technique** tab as a library that belongs to no trainee (user, 2026-11-07 and
  2026-11-18). See "Technique tab" above.
- **Streak calendar:** a month view (swipeable) of this trainee only:
  - trained days get a stamp (e.g. a Pokéball or their avatar sticker),
  - past assigned days that weren't ticked are shown as missed (subtle, not shaming),
  - future assigned days are outlined as "scheduled".
- **History list:** completed sessions only, newest first, with the date and the drills done (from the snapshot).
- Make it fun and kid-friendly. It should feel like a trainer card.
- Built in part 7: `ProfileScreen` + `ProfileViewModel` (route `trainee/{traineeId}`), titled "Trainee card".
  `domain/DayStatus.kt` decides each day's mark: Trained (sticker on a gold wash), Scheduled (teal ring,
  also today until it's ticked), Missed (small grey dot), Excused (short grey dash), with a legend below
  the grid. Stats are all-time and don't change with the month shown. The streak calendar has a fixed height
  so the page doesn't jump between months. `MonthBar`, `SwipeableMonth` and `DayNumber` in `ui/components`
  are shared with the main Calendar. Deleting the trainee from the editor closes the profile too (`isGone`).

## Data model (Room)

```
Trainee(id, name, nickname?, birthYear?, level, dominantHand, avatarKey, createdAt, coachNote?)
Drill(id, name, category, defaultDurationMin?, defaultReps?, description?, archived, otherSkills, level?, formats)
PlannedDrill(id, date: LocalDate, drillId, position, durationMin?, reps?, notes?)
Assignment(traineeId, date: LocalDate)                      // primary key (traineeId, date)
TrainingRecord(id, traineeId, date: LocalDate, completedAt) // unique (traineeId, date)
TrainingRecordDrill(recordId, position, drillName, category, durationMin?, reps?, otherSkills, drillId?)  // snapshot (DB 5 added otherSkills; DB 8 added drillId, no foreign key; older rows linked by name only when one drill had it)
Clip(id, fileName, shot, recordedOn, durationMs, sizeBytes, hitMs?, addedAt)  // DB version 6; version 7 dropped traineeId; the file is in ClipFiles
TacticPlay(id, name, mode, updatedAt)                        // DB version 9, table tactic_play
TacticFrame(id, playId, position, players, shuttle, arrows, caption)  // tactic_frame, cascade on play delete; dots and arrows as text (TacticCodec)
ClipDrawing(id, clipId, positionMs, sketches)                // DB version 10, table clip_drawing, cascade on clip delete; marks as text (SketchCodec)
```

Where it lives (built in part 2):
- `domain/model/`: plain Kotlin models. `domain/repository/`: repository interfaces. `domain/`: use cases
  (`SetAttendanceUseCase`, `StreakCalculator`). The domain layer has no Android or Room imports.
- `data/local/`: Room entities, DAOs, converters, mappers. `data/repository/`: `Room*Repository` implementations.
- `di/DataModule.kt`: Hilt bindings, plus the app-wide `Clock`. Always get "today" from the injected `Clock`.
- Room schemas are exported to `app/schemas/` and committed. Bump the DB version and write a migration
  for every schema change; never use destructive fallback (it would wipe training history).
- Enums are stored by name, so renaming an enum entry needs a migration.

Rules (enforce in use cases/repositories, not only in the UI, and unit-test them):
- Store `LocalDate` with a Room `TypeConverter` (epoch day `Long`).
- A `TrainingRecord` can only be created when `date <= today` and the trainee is assigned to that date.
- **The past is immutable:** when a record is created, **snapshot** the day's drills into
  `TrainingRecordDrill`. Later edits to the calendar or the drill library never change history on their own.
  One exception, decided by the user on 2026-11-18: when the coach changes the skills of a drill that has past
  sessions, the drill editor asks "Update past sessions too?" (Update past sessions / Only from now on; dismissing
  goes back to editing). Yes rewrites only the skills (`category`, `otherSkills`) of that drill's snapshots, found
  by `drillId`; names, minutes and reps stay. Name, level, format and minute changes never ask.
- Unticking "Trained" deletes that record. Unassigning a trainee from a day also deletes that day's record.
  Deleting a trainee deletes their assignments and records (foreign-key cascade).
- Deleting a drill **archives** it (it disappears from the library) and removes it from days **after**
  today. Past days and today keep showing it, and training records are never touched.
- Ticking "Trained" twice is a no-op: the first snapshot wins.

Streaks (compute in `domain/`; don't store them):
- A streak counts **consecutive assigned sessions that were trained**. Days with no assignment don't break it.
- A past assigned day without a record breaks the streak.
- Today's assignment that isn't ticked yet doesn't break it.
- An **Excused** day neither counts nor breaks it (see below).
- Best streak = the longest such run ever.

### Product decisions (user, 2026-11-03)
- **One session per trainee per day.** No morning/evening sessions. Don't add a session layer.
- **Excused days** (to build in part 6): on today or a past day, each assigned trainee is **Trained**,
  **Excused** (sick, school trip) or unmarked, which counts as missed once the day is past. Trained and
  Excused exclude each other: setting one clears the other. Excused is stored as a new
  `assignment.excused` column (DB version 2, via a Room `@AutoMigration` with default 0, which keeps
  existing data). `StreakCalculator` skips excused days.
- **Backup** (later, moved back on 2026-11-04 because only the coach uses the app for now): export
  everything to a single JSON file through the Android share/save sheet, plus import from such a file.
  No accounts and no server. Android auto-backup stays on as a safety net.
- **Languages: English and Vietnamese** (user, 2026-11-05; replaces "English only"). All text goes in
  `values/strings.xml` and `values-vi/strings.xml`; lint fails the build if a translation is missing. The app name,
  sticker names and each language's own name are `translatable="false"`. Drill and trainee names and descriptions
  are the coach's own data and aren't translated, seeded drills included. The badminton terms were my first
  draft and are the user's to review. Vietnamese has one plural form, so its plurals only need `other`.
- **Trainer-only for now.** No PIN or kid mode. Later there will be a **trainee role that can only see
  their own progress page** (profile, streak calendar, history). So keep the Trainee Profile
  self-contained, without trainer-only actions mixed into its main content.
- **Trainee form** has all three optional fields: birth year, level, dominant hand.
- **Release builds**: first release 0.6.0 made on 2026-11-03 at the user's request (see "Release builds").
  0.7.0 made on 2026-11-04 (database version 4), with the upgrade from 0.6.0 tested on the emulator.
  0.8.0 made on 2026-11-04 (database version 5), with the upgrade from 0.7.0 tested on the emulator.
  0.9.0 made on 2026-11-06 (database version still 5), with the upgrade from 0.8.0 tested on the emulator.
  0.10.0 made on 2026-11-07 (database version 6, clips), with the upgrade from 0.9.0 tested on the emulator.
  0.11.0 made on 2026-11-07 (database version still 6): clips moved to the Technique tab. No upgrade test needed.
  0.12.0 made on 2026-11-18 (database version 7): clips became a library without a trainee, comparing removed. Upgrade
  from 0.11.0 tested on the emulator: a clip with a marked hit kept its shot, date, hit and video.
  0.13.0 made on 2026-11-18 (database version still 7): one Training time card on the trainee card. No upgrade test needed.
  0.14.0 made on 2026-11-19 (database versions 8 and 9): past-sessions fix, Trainees quick view, Tactics tab with Focus.
  Upgrade from 0.13.0 tested on the emulator: a trained session kept its drill and minutes, changing that drill's skills
  offered to update the 1 past session (so the name link worked), and the Tactics tab opened empty.
  0.14.1 made on 2026-11-19 (database version still 9): arrows start on a dot, one Arrow tool. No upgrade test needed.
  0.14.2 made on 2026-11-19 (database version still 9): arrows follow their dot; playback hides arrows, shuttle first.
  No upgrade test needed.
  0.14.3 made on 2026-11-19 (database version still 9): Play goes on from the frame shown; frame note removed.
  No upgrade test needed.
  0.15.0 made on 2026-11-19 (database version 10, adds clip_drawing): duplicate a play (⋮ menu); draw on clips with
  pen, arrow, circle and angle. Upgrade from 0.14.3 tested: the clip and its hit mark were kept, and drawing works.

## Theme & assets

Root `assets/` is the **local-only design reference** (not the Android `assets/` folder); it is ignored by Git.
See `assets/STICKERS.md` in the maintainer's local checkout.
- `calendar.jpg`, the "Poketober 2026" sticker calendar, is the **main visual reference**.
- The 29 stickers are already converted to `app/src/main/res/drawable-nodpi/sticker_<key>.webp` (512px). These
  app image files are local-only and ignored by Git. They have opaque white backgrounds, so always render them on
  a white rounded surface.
- `mascot_dragonite.webp` (transparent) is the **trainer's avatar**. Show it in the top app bar (e.g.
  "Coach Dragonite" greeting on Calendar), next to the attendance ticks on Day Detail, and in empty
  states / the splash screen. It's **not** in the trainee avatar picker. It's transparent, so it needs
  no white backing.

Style direction (from `calendar.jpg`):
- Clean white cards, thin light-grey grid lines, rounded corners, generous padding.
- Colours: coral red (like the "Poke" lettering) is **primary**, teal/sky blue (like "tober 2026" and the
  stars) is **secondary**, and near-black is used for the top bar and headers. Sample exact hex values from
  the image and generate the full M3 colour scheme from them. Support light and dark themes.
- Playful but readable: a rounded font (e.g. Nunito or Fredoka via downloadable Google Fonts), sticker
  avatars, and a small Pokéball-style motif for the FAB, streak stamps and empty states. Don't use official
  Pokémon logos or trademarked fonts.
- Use real Material 3 components (TopAppBar, NavigationBar, Cards, FAB, Chips, Dialogs). Theme them;
  don't reinvent them.

Layout structure (built in part 1, keep it consistent):
- `VyvyanApp` = `Scaffold` holding only the bottom `NavigationBar` (with `contentWindowInsets = WindowInsets(0)`)
  plus a `NavHost`. Tabs show a filled icon when selected and an outlined one otherwise, always with a label.
- Every screen draws its own `VyvyanTopBar` (the dark header band with an optional teal overline). Top-level
  tabs show `TrainerAvatar` on the right. Detail screens (e.g. Day Detail) use the same bar with a back arrow.
- A screen that needs a FAB or snackbar uses its own `Scaffold(contentWindowInsets = WindowInsets(0))`, so
  insets aren't applied twice.
- Colours come from `MaterialTheme.colorScheme` roles. The only extras are `VyvyanTheme.extraColors`
  (header band, charts). Never hard-code hex values in screens.
- Spacing scale: 4, 8, 12, 16, 24, 32 dp. Screen edge padding 16dp. Empty states use `EmptyState`.

Asset rules:
- Map stickers through one `Stickers` object (`avatarKey` → `@DrawableRes` + display name). Profiles
  store the stable key, never a resource ID. Unknown key → fallback sticker.
- Never rename a shipped sticker file (that would break stored keys). Add new ones instead.
- Resource names must be lowercase `[a-z0-9_]` and can't start with a digit. Downscale new art to
  ~512px WebP. Leave originals in root `assets/` untouched.
- The stickers are fan art by "Yellowdog". The originals and app copies stay local-only; earlier Git
  commits still contain them unless history is separately rewritten.

## Code conventions

- Packages:
  ```
  com.vyvyan.badminton/
    data/        (Room entities, DAOs, database, repositories)
    domain/      (models, use cases: SetAttendanceUseCase, StreakCalculator, ...)
    ui/theme/    (Color.kt, Theme.kt, Type.kt, Shape.kt)
    ui/calendar/ ui/day/ ui/drills/ ui/trainees/ ui/profile/ ui/technique/ ui/clips/ ui/tactics/
    ui/components/ (shared composables: StickerAvatar, TrainerAvatar, VyvyanTopBar, EmptyState,
                    AvatarPicker, MonthGrid, NumberField, ...)
    navigation/
  ```
- `MonthGrid` is shared by the main Calendar and the profile streak calendar. Build it once, with
  a slot for cell content.
- One `XxxScreen` (stateless, takes UI state + callbacks) and one `XxxViewModel` per screen. A thin
  `XxxRoute` composable wires them together. Every screen gets a `@Preview` with fake data.
  - ViewModels are `@HiltViewModel`. Get them with `hiltViewModel()` from
    `androidx.hilt.lifecycle.viewmodel.compose` (not the older `androidx.hilt.navigation.compose`).
  - Expose one `StateFlow<XxxUiState>`. List screens use `stateIn(WhileSubscribed(5_000))`. Forms keep a
    `MutableStateFlow` and set `isDone` when the screen should close. Close with a guarded pop
    (`popBackStackFrom(route)`) so a double close can't pop the tab underneath.
  - Navigation arguments reach the ViewModel through `SavedStateHandle`. Keep the arg name as a
    constant on the ViewModel.
- Test helpers live in `app/src/test/.../testing/`: `MainDispatcherRule` and fake repositories. Reuse
  and extend them instead of writing new fakes per test.
- All user-facing strings go in `strings.xml`. Every icon and image needs a content description.
  `ExtendedFloatingActionButton` also needs `Modifier.semantics { contentDescription = label }`
  (its text isn't exposed to accessibility services in this Material 3 version).
- Touch targets ≥ 48dp. Text must stay readable over sticker decoration.
- LazyColumn keys must be unique across all item types: prefix them (`"drill-$id"`, `"trainee-$id"`).
- Dates and weekday names in composables use `currentLocale()` (lint flags `Locale.getDefault()` there).
  `weekdayDateText()` gives "Friday, November 6". Check new text in Vietnamese too, with long dates.
- No `!!`. No blocking calls on the main thread. Use Room's suspend/Flow APIs.
- Unit-test ViewModels and use cases with a fixed `Clock`, especially "past days only", snapshots and streaks.
- Attendance changes go through `SetAttendanceUseCase` (Unmarked / Trained / Excused). Never write
  records or the excused flag directly from UI code.

## Working agreement

- Work in small, verifiable slices (see `.agents/skills/incremental-implementation`). Suggested order:
  1. ✅ Project scaffold, theme, bottom nav with empty screens, `Stickers` + `StickerAvatar`.
  2. ✅ Room schema + repositories + use cases + tests (incl. streaks).
  3. ✅ Drills library + seed data.
  4. ✅ Trainees list + Add/Edit trainee with avatar picker.
  5. ✅ Calendar month grid.
  6. ✅ Day Detail (drills, assignments, Trained/Excused ticks; DB v2 migration for `excused`).
  7. ✅ Trainee Profile: stats, streak calendar, history.
  8. ✅ Coach's note on each trainee: free text on what to improve or what's going well.
  9. ✅ Drag-and-drop drill reordering on Day Detail.
  10. ✅ Next session card on the profile, and drill tags (the tags replace the planned "difficulty level").
  11. ✅ Copy a week's plan. (The per-session coach note was dropped by the user on 2026-11-04: the note on
      each trainee is enough.)
  12. ✅ Progress on the trainee card: hours per skill, year activity grid. (Ring and bars merged into one Training
      time card on 2026-11-18.)
  13. ✅ Settings: Vietnamese, language switch, and a light/dark switch.
  14. ✅ Badges for total training time.
  15. ✅ Clips in the Technique tab, now a library that belongs to no trainee (comparing was removed on 2026-11-18).
  16. ✅ Trainees quick view, and correcting past sessions when a drill's skills change.
  17. ✅ Tactics tab: court board with formations, arrows, frames, playback and Focus.
  18. Backup: export/import JSON file (when others start using the app, or before a phone change). Postponed by the
      user on 2026-11-07.
- After each slice: build, run the tests, and summarize what changed and how to see it on the device.
- Commit each part once it's verified (build, tests, lint, on-device check), one commit per part,
  so the history shows clear progress (the user's preference). Push only when asked. Ask before adding dependencies.
- GitHub: `origin` is github.com/tamngocphung-vn/vyvyan, **private** since 2026-11-06, shared with friends as
  collaborators. Artwork is excluded from new commits, but previous commits retain it unless Git history is
  separately rewritten. Decide how to handle history before making the repository public.
- If a requirement here is ambiguous, ask instead of guessing, and update this file once it's decided.
- If the user suggests something the app already has, or that overlaps with it, say so and discuss it before
  recording or building it. They can't be expected to know what's already in the code.

## Draft ideas (from the user, 2026-11-04; not decided, don't build yet)

- **Reference page:** a collection of videos from YouTube, Facebook, TikTok etc. to watch later.
- **Quick technique check** (2026-11-07; direction agreed, build not started): the coach reviews trainees' clips, and
  AI drafts feedback for the coach to approve or edit before a trainee sees it. Cloud AI is acceptable. Clips come from
  trainees, so expect low quality like 480p and 30 fps, and don't require better. A first test on four rally clips:
  body position and follow-through were readable; timing and contact point only roughly; grip not at all. The coach
  corrected my shot types (1 of 3 right, see `LESSONS.md`), so the coach picks the shot type, and the checks must suit
  it: clear, full smash and stick smash differ. Tutorial source: notes on BadmintonInsight's YouTube smash video.
  Planned order: AI drafts for one stroke, then progress over time. (Side-by-side comparing was built first and removed
  on 2026-11-18 as not needed; the clip library stays.)
- **Skill badges** (2026-11-06; for later): badges for enough hours on one skill, such as Clear, Drop shot or Smash.
  Time per skill already exists in `domain/TrainingProgress.kt`. `set3` has 6 unused badges.
- **Attendance badges** (2026-11-06; for later): for showing up, such as 10 sessions in a row, using the existing
  streaks. Good for kids who can't train as many hours.
- An "All-rounder" badge for time on every skill was suggested on 2026-11-06. The user said not for now.
- **Branching plays** (2026-11-19; not for now): frames 4a and 4b after frame 3. Discussed: copying a play from a frame,
  or real branches with Play stopping at the fork to ask the trainee. The user will explore it another way first.

## Out of scope for now (future ideas; don't build yet)

Multiple trainers/accounts, cloud sync, multiple sessions per day, notifications/reminders, XP and a
"Pokédex" of mastered drills, video clips per drill, more languages, iOS.
