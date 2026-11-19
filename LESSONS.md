# Lessons learned

Rules that came out of past mistakes, kept for future Claude sessions and subagents. **Read this before starting a
task.** When something goes wrong, a check catches a mistake, or the user corrects you, add a rule to the right
section: one bullet, the rule first, then the reason in a few words, with the date it was learned.

Keep it short. A rule that became a permanent convention moves into CLAUDE.md and is deleted here. A rule about
something that can't happen again (a one-off setup step, a bug since fixed for good) is deleted. Compacted on
2026-11-19.

## Working with the user

- **Say when a plan leaves out the feature they're waiting for.** If groundwork comes first, say plainly in the plan
  and in each hand-off that the headline feature isn't in it yet, and ask whether to go straight to it. Check the
  request again before each release. (2026-11-08: two clip releases shipped without the AI analysis they wanted.)
- **Don't guess the shot type from a clip.** Ask the coach for the shot and rally context before judging technique,
  and say what can't be seen. (2026-11-07: I called a clear a jump smash and judged it against smash instructions.)
- **When unsure what an asset is, ask.** Use a neutral key, mark it `?` in STICKERS.md, and rename keys only before
  data uses them. (2026-11-03: a sticker I guessed as "mystery_spider" was Eternatus.)

## Builds, Gradle and the test runner

- **If the `android-test-runner` agent type isn't listed, use `general-purpose` with `model: haiku`** and tell it to
  read and follow `.claude/agents/android-test-runner.md`. New agent files only load at session start.
- **Check counts that look wrong.** The runner once reported 1/1 device tests when 9 had run (it read only the first
  `<testsuite>` of a multi-suite XML). Ask it to sum every suite, and look at the XML yourself if a number surprises.
- **Trust Gradle's `BUILD SUCCESSFUL/FAILED` line, not the exit code** of a piped command: zsh has no `PIPESTATUS`,
  and `tail` reports its own exit code.
- **A resource error that makes no sense means stale cached output.** Rerun with `clean ... --no-build-cache`; an error
  path outside the checkout you're building is the giveaway. Build caching is off for this project because of this.
- **The Gradle hook matches commands only where gradlew runs** (line start or after `; & | (`). Put text that looks
  like a Gradle command into files with Write/Edit, not inline in Bash. After changing the hook, run
  `bash .claude/hooks/test-gradle-guard.sh`.
- **Adding an androidTest library: declare its runtime counterpart at the same version in `implementation`.** AGP pins
  the device-test classpath to the app's versions, which broke `runTest` (coroutines) and `room-testing`
  (serialization). Check first with
  `./gradlew -q :app:dependencies --configuration debugAndroidTestRuntimeClasspath | grep <lib>`.
- **Look up current versions** (services.gradle.org, Google Maven `maven-metadata.xml`) instead of guessing them.

## Emulator and adb

- **Protect the Mac.** Check `vm_stat` before heavy steps and stop idle Gradle daemons (`./gradlew --stop`). If adb
  hangs or system services are missing, check `ps -Ao pcpu,comm | sort -rn | head`, then `adb emu kill`, wait until no
  `qemu-system` process is left, and start again with `emulator -avd Medium_Phone_API_37.0 -no-snapshot-load` (keeps
  app data). (2026-11-04 and 11-07: the emulator crashed and froze the Mac.)
- **Every wait loop gets a time limit**, and multi-screen adb flows get `timeout: 300000` or are split into 2–3 calls.
  A timed-out command keeps running in the background: wait for it or stop it before sending more input.
- **After a boot, "System UI isn't responding" is common.** Tap **Wait** and start the app again. Cold starts show the
  splash for 8 s or more.
- **Use the `dump()` helper, which checks for "dumped to".** A failed `uiautomator dump` still exits 0 and leaves the
  old file, so stale dumps look like UI bugs. Retry dumps, and pick the right match when a label appears twice.
- **Wait before screenshots, and read the screenshot before calling something a bug.** Tab switches crossfade (2 s),
  sheets can take 5 s, and a sheet moves when the keyboard closes, so read bounds from a fresh dump before tapping.
  The `tap()` helper sleeps 3 s afterwards: for animations, tap with `input tap`, not `tap()`.
- **To check an animation, slow it down:** `adb shell settings put global animator_duration_scale 10`, take normal
  screenshots, then set it back to 1. Screenshots can take 0.5–2.5 s each, too slow for a 1.5 s animation; Compose
  animations follow the scale, `delay()` doesn't. (2026-11-19.)
- **A black screenshot means the screen is asleep:** `input keyevent KEYCODE_WAKEUP`, then `wm dismiss-keyguard`. If
  dumps fail with "Permission denied" on `/sdcard`, write them to `/data/local/tmp` instead.
- **Typing:** tap the field, wait 1 s, type short words with `input text` (`%s` for spaces), and check the value in the
  dump before saving. (A long `input text` once typed only "Sh", which then got saved.)
- **Short checks run faster from the main session with plain `adb`**; the hook only guards Gradle. Load sample data
  after device tests, because they uninstall the app.
- **Don't delete with `rm` inside `sh -c`** (or `rm -f $VAR/*`): a safety check blocks it. Use a fresh folder name, or
  empty a file with `: > file`. Never work around the check.

## Shell (the Bash tool runs zsh)

- **Quote globs in flags:** `--include='*.kt'`, or zsh fails with "no matches found".
- **zsh doesn't word-split variables:** use `for a b in 1 2 3 4; do` or `${=var}`, and check the output with `ls`.
- **Never pipe into a bare `cat >> file` without a heredoc:** it waits for input until the command times out.

## Android and Compose code

- **Search all of `app/src` (tests and previews too) before removing a field, string or function.** (2026-11-06: a
  removed field took two failed builds to find.)
- **Material Symbols icons here use y from -960 to 0 inside `<group android:translateY="960">`.** Copy an existing
  `ic_*.xml` as the template, and look at a new icon on the device. (2026-11-18: `ic_info` drew nothing.)
- **Check the longest text, not the typical one**, in both languages: top bar titles stay on one line, and dates leave
  out the year when it's this year. (2026-11-05: "Chủ Nhật, 29 tháng 11, 2026" hit the status bar.)
- **Clear a one-shot UI state only after `showSnackbar` returns.** Clearing it first removes the `LaunchedEffect`,
  which cancels the snackbar. ViewModel tests can't catch this; check messages on the device.
- **Chart and board colours get the palette check in the `dataviz` skill**, against each theme's surface. The M3 roles
  are tuned for text and fail as filled shapes. Keep the results in `VyvyanTheme.extraColors`.
- **Drag to reorder: swap when the row's leading edge passes the neighbour's middle,** and wait for a new layout before
  the next swap. Swapping on "middle over neighbour" flickers with rows of mixed heights.
- **An overlay on the video needs `resizeWithContentScale(...).fillMaxSize()`.** The resize modifier only caps the
  size, so a bare `Canvas` there is 0×0: it draws nothing and gets no touches. (2026-11-19: clip drawing did nothing.)
- **Mixed-type bind arguments need `arrayOf<Any>(...)`** (or `arrayOf<Any?>`); Kotlin 2.4 rejects the inferred type.

## Assets

- **"Transparent" images can be fake:** JPEGs from clip-art sites have the checkerboard painted in. View the result on
  a dark background, and clear every background-coloured pixel, not only edge-connected ones.
- **Keep artist credits and watermarks.** Tell the user instead of removing them.
