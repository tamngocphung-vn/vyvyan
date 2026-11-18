# Lessons learned

A running log of mistakes, surprises, and better ways of working, kept for future Claude sessions and
subagents. **Read this before starting a task. Add an entry whenever something goes wrong, a check
catches a mistake, or the user corrects you.**

Entry format: `### YYYY-MM-DD: short title`, then **What happened**, **Why**, and **Rule**. Keep each
entry short. When a rule becomes a permanent convention, move it into CLAUDE.md and mark the entry
`(promoted)`.

---

### 2026-11-03: Android resource names (promoted)
- **What happened:** The sticker source files are named like `861854180_..._n.jpg`.
- **Why:** Android resource names must be lowercase `[a-z0-9_]` and must not start with a digit.
- **Rule:** Rename assets before copying them into `res/`. Mapping is in `assets/STICKERS.md`.

### 2026-11-03: "Transparent" images can be fake
- **What happened:** `dragonite.jpeg` had a grey/white checkerboard baked into the pixels. The first
  edge flood-fill missed an enclosed pocket between the head and an antenna.
- **Why:** JPEG has no alpha. Clip-art sites paint the checkerboard into the image.
- **Rule:** View any "transparent" image on a dark background before shipping it. Clear every
  background-coloured pixel, not only the edge-connected ones, when the subject has no such colours.

### 2026-11-03: Don't scrub artist credits
- **What happened:** The Dragonite doodle has a tiny artist URL near the feet.
- **Rule:** Keep attribution and watermarks. Tell the user instead of removing them.

### 2026-11-03: Identify assets by looking, and flag uncertainty
- **What happened:** I guessed one sticker as "mystery_spider". The user said it is Eternatus.
- **Rule:** When unsure, use a neutral key, mark it `?` in STICKERS.md, and ask. Rename keys only
  before any data uses them.

### 2026-11-03: git identity wasn't configured
- **What happened:** `git commit` would have failed. No `user.name` or `user.email` was set.
- **Rule:** Check `git config user.email` before the first commit. Set it repo-locally from the user's
  account email and tell them.

### 2026-11-03: zsh glob in grep flags
- **What happened:** `grep -rn ... --include=*.md` failed with "no matches found".
- **Why:** zsh expands the unquoted glob before grep sees it.
- **Rule:** Quote globs in flags: `--include='*.md'`.

### 2026-11-03: zsh doesn't word-split variables
- **What happened:** `for p in "a b" ...; do set -- $p` produced empty `$1`/`$2`, creating `ic_.xml`.
- **Why:** The Bash tool runs zsh. Unquoted `$p` stays one word in zsh.
- **Rule:** Use zsh multi-variable loops (`for src dst in a b c d; do`) or `${=p}`. Check outputs with `ls`.

### 2026-11-03: New subagent definitions load only at session start
- **What happened:** `.claude/agents/android-test-runner.md` was created mid-session, and the
  `android-test-runner` agent type wasn't found.
- **Rule:** In the session that creates an agent, use `general-purpose` with `model: haiku` and tell it
  to read and follow the agent file. From the next session on, use the agent type directly.

### 2026-11-03: Renaming a res/ folder poisoned the Gradle build cache
- **What happened:** After moving `mipmap-anydpi-v26` to `mipmap-anydpi` (lint ObsoleteSdkInt), builds
  failed with `AAPT: resource mipmap/ic_launcher not found`, though the file was fine. Later, a fresh
  worktree of the part-1 commit failed the same way, even after `clean`, and the error pointed at the
  *main* repo's manifest path.
- **Why:** A bad resource output was stored in the local Gradle build cache and restored by later builds.
  Only `--no-build-cache` fixed it.
- **Rule:** `org.gradle.caching` is now off for this project. If a resource error makes no sense, rerun with
  `clean ... --no-build-cache`. An error path pointing outside the checkout you're building means
  cached output.

### 2026-11-03: Verify reconstructed commits in a separate worktree
- **What happened:** Splitting work into part-1/part-2 commits meant rebuilding part-1 versions of
  shared files by hand. Building that commit in a `git worktree` is what exposed the cache problem.
- **Rule:** When a commit is assembled rather than built as-is, check it out in a scratch worktree
  (copy `local.properties`) and have the runner build it there. Then `git worktree remove`.

### 2026-11-03: Piping Gradle through tail hides the exit code
- **What happened:** The runner reported tail's exit code (0), not Gradle's.
- **Rule:** The runner uses `set -o pipefail`. Trust the `BUILD SUCCESSFUL/FAILED` line.

### 2026-11-03: Screenshots right after a tab switch catch the crossfade
- **What happened:** The Drills screenshot showed two empty states overlapping. It was the NavHost
  crossfade, not a layout bug.
- **Rule:** Wait 2s or more after navigating before taking a screenshot. Re-shoot before "fixing" overlaps.

### 2026-11-03: Device tests use the app's dependency versions
- **What happened:** All `connectedDebugAndroidTest` tests failed with
  `NoSuchMethodError: runBlockingK$default` from `runTest`.
- **Why:** AGP pins the androidTest classpath to the app's versions (`{strictly 1.9.0}` coroutines, from
  AndroidX), but `kotlinx-coroutines-test` 1.11.0 needs core 1.11.0.
- **Rule:** When adding a test library, also declare its runtime counterpart at the same version in
  `implementation`. **It happened again** with `room-testing` (part 6): `AbstractMethodError ...
  GeneratedSerializer.typeParametersSerializers` because AndroidX pinned kotlinx-serialization-core 1.7.3.
  Fixed by declaring serialization-core 1.8.1. Check the androidTest classpath *before* the first run
  whenever you add an androidTest dependency. Check with `./gradlew -q :app:dependencies --configuration debugAndroidTestRuntimeClasspath | grep <lib>`
  (it's a read-only task, so the hook allows it in the main session).

### 2026-11-03: Kotlin 2.4 rejects mixed-type `arrayOf(...)`
- **What happened:** `db.execSQL(sql, arrayOf(name, category, 10, description))` failed with
  `TYPE_INTERSECTION_AS_REIFIED_ERROR` (inferred `Comparable<*> & Serializable`).
- **Rule:** Give mixed bind-argument arrays an explicit type: `arrayOf<Any>(...)` (or `arrayOf<Any?>` with nulls).

### 2026-11-03: Emulator UI driving is flaky; keep it short
- **What happened:** In a long on-device flow, `adb shell input text "Shadow%sfootwork"` typed only "Sh"
  (which then got saved), `uiautomator dump` sometimes returned "null root node", and a screenshot after a
  tap caught the previous screen. The first tap on "Smash" hit the category header, not the row.
- **Rule:**
  - Retry dumps, wait 2.5s+ after taps, and pick the right match when a label appears twice (header and row).
  - Before typing, tap the field and wait 1s. Type short words with `input text` and check the field
    value in the dump before saving.
  - Run `pm clear` first so test data never lingers.
  - A few taps and a screenshot are quicker and more reliable from the main session with plain `adb`
    (the hook only guards Gradle). Use the subagent for builds, tests and long flows.

### 2026-11-03: ExtendedFloatingActionButton text isn't exposed to accessibility
- **What happened:** The "Add trainee" and "New drill" FABs had `text=""` and no content-desc in
  `uiautomator dump`, so a screen reader would announce an unlabelled button (and adb taps by text failed).
- **Rule:** Give every `ExtendedFloatingActionButton` `Modifier.semantics { contentDescription = label }`.
  After building a screen, check the dump: every clickable node needs text or a content-desc.

### 2026-11-03: Subagent reports can miscount; check surprising numbers
- **What happened:** The runner reported "1/1 device tests" when 9 had run. It read only the first
  `<testsuite>` in a multi-suite XML file.
- **Rule:** If a count doesn't match what you expect, check the XML yourself (it's quick) and fix the agent
  instructions, rather than trusting or re-running blindly.

### 2026-11-03: A failed `uiautomator dump` leaves the old file behind
- **What happened:** "NOT FOUND" taps and a "missing bottom bar" screenshot were really timing problems:
  `uiautomator dump` failed with "null root node" (exit code still 0), and `cat` read the previous dump.
  Screenshots also lag behind slow animations (a bottom sheet took over 5s).
- **Rule:** Use the `dump()` helper in the agent file, which checks for "dumped to". Wait longer before
  concluding a UI bug. Confirm with a fresh dump plus a screenshot taken after a long wait.

### 2026-11-03: Lint blocks `Locale.getDefault()` inside composables
- **What happened:** Formatting dates and weekday names in composables failed lint with
  `NonObservableLocale` (3 errors).
- **Rule:** In composables, use `currentLocale()` (`ui/components/CurrentLocale.kt`). `Locale.getDefault()`
  is fine in ViewModels and pure functions.

### 2026-11-03: The custom agent type is available from the next session
- **What happened:** `android-test-runner` became callable as a subagent type later in this session,
  without a restart.
- **Rule:** Call `subagent_type: android-test-runner` directly. Only fall back to general-purpose + Haiku
  if the type is reported missing.

### 2026-11-03: `rm` inside `sh -c` (and `rm -f $VAR/*`) is blocked by a safety check
- **What happened:** A command that cleared a scratch folder and deleted the emulator's DB journal files
  with `run-as ... sh -c 'rm -f ...'` was refused. The check can't see inside the script.
- **Rule:** Design commands that don't delete: use a fresh folder name instead of clearing one, and empty
  files with `: > file` instead of removing them. Never try to get around the check.

### 2026-11-03: Cold starts on the emulator show the splash for a while
- **What happened:** Screenshots right after `am start -S` or a theme switch showed the Android 12 splash
  (Dragonite on coral) or a still-loading list.
- **Rule:** After a cold start, wait 8s or more, or check the dump for an expected text before the screenshot.

### 2026-11-03: Mixed LazyColumn sections need prefixed keys
- **What happened:** Day Detail crashed on open: `Key "3" was already used`. Drills and trainees in one
  LazyColumn both used their database id as the key, and drill #3 collided with trainee #3. Unit tests
  couldn't catch it. The on-device walkthrough with sample data did.
- **Rule:** In a LazyColumn with more than one kind of item, use string keys with a type prefix
  (`"drill-$id"`, `"trainee-$id"`). Always open new screens on the device with realistic data before committing.

### 2026-11-03: Long adb walkthroughs exceed the 2-minute Bash default
- **What happened:** A 5-screen walkthrough with `waitfor` loops was moved to the background after 120s.
- **Rule:** Give multi-screen adb flows `timeout: 300000`, or split them into 2–3 calls. Use a `waitfor`
  helper (poll the dump for an expected text) instead of fixed sleeps. It's faster and more reliable
  on this slow emulator.

### 2026-11-03: The Gradle hook matched text, not just commands
- **What happened:** A heredoc that wrote docs mentioning a Gradle release task was blocked, and so was
  the first hook-test command. The pattern matched `gradlew ... assemble` anywhere in the command string.
- **Rule:** The hook now matches only where gradlew runs as a command (line start or after `; & | (`).
  Test it with `bash .claude/hooks/test-gradle-guard.sh` after any change. Put strings that look like
  commands into files (Write/Edit) rather than inline in a Bash command.

### 2026-11-03: Release and debug builds can't replace each other on a device
- **What happened:** Installing the release APK on the emulator meant uninstalling the debug app first
  (different signing keys). The next debug install will need the same.
- **Rule:** On the emulator that's fine (it clears test data). On the user's phone, only ever install
  release builds **over** each other, signed with the one key in `~/Documents/Vyvyan-release-key/`.

### 2026-11-03: Check real versions instead of guessing
- **What happened:** It was unclear which Gradle and AGP versions were current (knowledge cutoff).
- **Rule:** Look up the latest stable versions from `services.gradle.org` and the Google Maven
  `maven-metadata.xml` before writing `libs.versions.toml`.

### 2026-11-04: Device tests uninstall the app
- **What happened:** `connectedDebugAndroidTest` removed the app when it finished, so the sample data on the
  emulator was gone, and the `installDebug` after it was a fresh install, not an upgrade.
- **Rule:** Run device tests first, then install and load sample data. To test a real upgrade, install
  the old APK, add data, then install the new one over it, with no device tests in between.

### 2026-11-04: A timed-out adb command keeps running in the background
- **What happened:** A flow passed the Bash timeout and was moved to the background. The next command started
  tapping too, and the two runs interfered, which looked like a broken screen.
- **Rule:** After a timeout, wait for the completion notice before sending more input, or stop the task first.
  Check `dumpsys window | grep mCurrentFocus` too: after a cold boot, system "isn't responding" dialogs
  can block every tap.

### 2026-11-04: A bottom sheet moves when the keyboard closes
- **What happened:** A test tapped where the note field had been with the keyboard open. The keyboard was
  closed, so the sheet sat lower, the tap landed outside and closed it, and the typed text went nowhere. It
  looked as if tapping outside lost the note, which would have been a real bug, but the test was wrong.
- **Rule:** Read a field's bounds from a fresh dump before tapping. If a result looks like a bug, check the
  screenshot taken just before it to see whether the test did what it meant to do.

### 2026-11-04: Drag-to-reorder needs a swap rule that can't undo itself
- **What happened:** The usual sample swaps a dragged row with whichever row is under its middle. With rows
  of different heights, the row is still over the same neighbour after the swap, so it swaps back and flickers.
  Reviewing the first draft also caught auto-scroll counting distance twice. Both were found before building.
- **Rule:** Swap when the row's leading edge passes the neighbour's middle, and wait for a new layout before
  the next swap. Test reordering with rows of mixed heights and a list long enough to scroll.
  `input motionevent DOWN/MOVE/UP` can hold a drag at the screen's edge, which `input swipe` can't.

### 2026-11-04: Tell the user when their idea overlaps with what exists
- **What happened:** The user suggested drill grouping that overlaps with the existing drill categories. I wrote
  it down as a draft with a line about the overlap and moved on. They hadn't known categories existed, and
  asked to be told first next time.
- **Rule:** When a suggestion matches or overlaps something already built or planned, stop and ask, showing
  what exists today, before recording or building it. Now in CLAUDE.md's working agreement.

### 2026-11-04: Clearing a one-shot state too early cancels its own snackbar
- **What happened:** The calendar cleared "week copied" and then called `showSnackbar` in a `LaunchedEffect` that
  only exists while that state is set. Clearing it removed the effect, which cancelled the snackbar, so the
  message never appeared. The ViewModel tests passed because they never draw the screen.
- **Rule:** Clear a one-shot UI state after `showSnackbar` returns, and check messages on the device. Burst
  screenshots catch short-lived UI that a slow `uiautomator dump` misses.

### 2026-11-04: A theme's colours can fail as chart colours
- **What happened:** I planned to use the M3 primary, secondary and tertiary roles for the progress ring. The
  palette validator failed them on chroma and on telling grey from gold: those roles are tuned for text.
- **Rule:** Run the palette validator in the `dataviz` skill for every chart colour, against each theme's surface,
  and keep the result in `VyvyanTheme.extraColors`. A neutral "Other" fails chroma on purpose; judge it on
  separation and contrast.

### 2026-11-04: The emulator can overload the Mac and crash its own system
- **What happened:** After hours of use the emulator's Android system crashed ("Can't find service: window"), and
  after an `adb reboot` it still used about 9 CPU cores. The user saw everything as frozen, and adb commands hung
  past their timeouts.
- **Rule:** If adb hangs or services are missing, check `ps -Ao pcpu,comm | sort -rn | head`. Don't keep sending
  input. Run `adb emu kill` and start it again with `emulator -avd Medium_Phone_API_37.0 -no-snapshot-load`, which
  keeps app data. Check `adb devices` before a device test run. Keep adb steps short, so a stall shows up early.

### 2026-11-05: Check the longest text, not the typical one
- **What happened:** The Day Detail title looked fine in Vietnamese on Thursday the 5th, but "Chủ Nhật, 29 tháng 11,
  2026" wrapped onto two lines and hit the status bar. Long English dates had the same problem all along.
- **Rule:** When adding a language or a new title, look at the longest case on the device. Top bar titles stay on
  one line, and dates leave out the year when it's this year.

### 2026-11-06: Search for every use before removing a field
- **What happened:** Removing `sessionsThisMonth` left it in a screen preview and in a test, which took two failed
  builds to find. A search after the first failure would have shown both.
- **Rule:** Before removing a field, string or function, search all of `app/src`, tests and previews included.

### 2026-11-07: Shot type can't be judged from body position alone
- **What happened:** In a test on rally clips I called a shot a jump smash, but the coach said it was a clear: the player
  was forced to the rear court. Another I rated "possibly a slice or drop" was a stick smash. I then judged those
  shots against full-smash instructions, so some comments measured them against the wrong stroke.
- **Rule:** Ask the coach for the shot type and rally context before comparing technique. Don't give a technique
  verdict on a guessed shot type, and say what can't be seen instead of guessing.

### 2026-11-07: Watch the Mac's memory, and never wait for a device without a time limit
- **What happened:** The emulator crashed again, and my restart started a new one before the old one had exited, so
  it never came up. My script waited for it with no time limit while the Mac ran out of memory, and the user saw
  everything freeze.
- **Rule:** Check `vm_stat` before heavy steps. Stop Gradle daemons when idle (`./gradlew --stop`). After
  `adb emu kill`, wait until no `qemu-system` process is left before starting a new one. Every wait loop gets a
  time limit.

### 2026-11-08: Say when a step leaves out the feature the user is waiting for
- **What happened:** The user asked for AI analysis of smash videos. I proposed building clip comparison first and
  AI later; they agreed to "Step 1", and I shipped two releases of clips without any AI. They then said the feature
  was the wrong idea: what they wanted was the AI analysis.
- **Rule:** When a plan builds groundwork first, say plainly in the plan and in each hand-off that the headline
  feature isn't in it yet, and ask whether to go straight to it. Check the request again before each release.


### 2026-11-18: Material Symbols paths here sit above the viewport
- **What happened:** The new `ic_info` drawable showed nothing on the device. Its path was right, but it used y values
  from -960 to 0, like the other icons, and I left out the `<group android:translateY="960">` they all wrap it in.
- **Rule:** Copy an existing `ic_*.xml` as the template for a new icon, and look at it on the device before saying
  it's done.
