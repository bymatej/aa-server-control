# AGENTS.md — maintainer instructions for AI agents (and humans)

`CLAUDE.md` is a symlink to this file. Edit **this** file only.

## What this project is

A tiny native Android app (`dev.local.aaswitch`, Java, no runtime dependencies) that starts, stops
or restarts **only** the Android Auto *developer head unit server* by tapping Android Auto's own
developer menu through a narrow Accessibility Service. Entry points: main app, two widgets, a
Quick Settings tile, and an opt-in "AA Restart" launcher for Samsung Modes and Routines.

Out of scope (do not add): Wi-Fi Direct automation, hotspot, other Android Auto settings, pairing,
USB Android Auto, head-unit/tablet control, network features, root/Shizuku/ADB, analytics.

Accessibility must stay optional (manual mode must keep working without it).
No documented, unprivileged API exists to start/stop the head unit server (it is only exposed in
Android Auto's developer overflow menu; the DHU docs describe the manual menu). That is why the
Accessibility approach is used. Re-check this before large changes.

## Architecture

| File | Role | Android? |
|---|---|---|
| `ServerPlan` | Per-request phase machine (INITIAL → STOPPING/STARTING → DONE) | pure |
| `MenuReader` | Bounded, package-checked scan of a `UiNode` tree; verified-ancestor click | pure |
| `CommandEngine` | The one bounded state machine: timing, caps, stale/ambiguous/lock/foreground handling → `Outcome` | pure |
| `Outcome`, `Origin` | Result codes / entry points (persisted by enum name) | pure |
| `UiNode` | Interface over accessibility nodes (fakes in tests) | pure |
| `AndroidUiTree` | `AccessibilityNodeInfo` → `UiNode`, releases nodes per tick | Android |
| `ServerAccessibility` | Service: arms engine, ticks on main looper only during a request | Android |
| `CommandLauncher` | Shared prechecks, arms service, opens AA settings, reports results | Android |
| `ControlActivity` | Private (non-exported) trampoline for widget/tile PendingIntents | Android |
| `RoutineActivity`, `RoutineOptIn` | Opt-in exported launcher, component disabled by default | Android |
| `MainActivity` | UI | Android |
| `ServerWidget`, `RestartWidget`, `RestartTile` | Widgets and QS tile | Android |
| `ResultStore`, `Messages` | SharedPreferences (last result, opt-in) and user strings | Android |

Two modes: if the accessibility service is not connected, `CommandLauncher.launch` only opens
Android Auto settings and records `MANUAL_MODE` with a per-command hint (no automation at all).

Flow (automatic mode): entry point → `CommandLauncher.launch` (locked? AA settings resolvable?
service on? not busy?) → `ServerAccessibility.begin` → open `com.android.settings.action.IA_SETTINGS` in
`com.google.android.projection.gearhead` → ticks every 250 ms: scan → click "More options" →
click "Start/Stop head unit server" → reopen → confirm opposite item → `Outcome`.

## Invariants (tests enforce most of them — keep it that way)

1. **One state machine.** Every entry point goes through `CommandLauncher` → `CommandEngine`.
2. **One request at a time.** A second request gets `BUSY`; nothing is queued or retried.
3. **Bounded.** 20 s hard limit, 8 s for settings to appear, 6 s without recognised labels,
   3 s stale menu, ≤4 overflow opens, exactly one click per server phase, 400 nodes, depth 32.
4. **Fail closed.** Ambiguous/duplicate items, unknown labels, foreign foreground app, lock/screen
   off, failed click, stale menu → stop and report; never guess, never tap coordinates.
5. **Read nothing foreign.** Check `packageName` before reading text/description/children of *any*
   node; skip foreign and invisible subtrees; check every ancestor before clicking.
6. **No idle work.** `onAccessibilityEvent` stays empty; no polling, jobs, alarms, wakelocks.
7. **Menu ≠ health.** Never claim the server answers connections; wording says "menu confirms".
8. **Privacy.** No `<uses-permission>` at all, no logging of UI content, no network.
9. **Exported components:** only `MainActivity`, `RoutineActivity` (disabled until opt-in, ignores
   intent data, RESTART only), `ServerAccessibility` and `RestartTile` (system bind permissions).
   PendingIntents are explicit and `FLAG_IMMUTABLE`.
10. **No keyguard bypass.** Tile uses `unlockAndRun`; launcher refuses when locked.
11. **No global actions or gestures** (`canPerformGestures=false`, no `performGlobalAction`).

## Commands

```bash
./gradlew :app:testDebugUnitTest                 # JVM unit tests (fast, no device)
./gradlew :app:lintDebug                         # lint, must report "No issues found"
./gradlew :app:assembleDebug                     # debug APK
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest   # emulator only!
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk         # signature + no permissions
```

Requirements: JDK 17+ (CI uses 21), Android SDK platform 37 (`ANDROID_HOME` or `local.properties`).
Always set `ANDROID_SERIAL` to an emulator before connected tests — never install on a user's
phone without explicit approval.

## Versions (check official compatibility before bumping)

AGP 9.5.3 → Gradle ≥ 9.6.0 (wrapper 9.6.1, SHA-256 pinned in `gradle-wrapper.properties`),
JDK ≥ 17, build-tools ≥ 36.0.0, max API 37. `compileSdk = targetSdk = 37`, `minSdk = 26`.
Version name/code live in `gradle.properties` (`appVersionName`, `appVersionCode`).
Do not move to beta SDKs just to raise a number.

## Coding conventions

- Java 17, framework APIs only. Adding any runtime dependency needs a strong reason.
- Put logic in the pure classes and unit-test it with `FakeNode` / `FakeAndroidAuto`.
- Strings in `res/values/strings.xml`; errors must say what to do next.
- Guard newer APIs with `Build.VERSION.SDK_INT`; lint must stay clean (see `app/lint.xml`).
- Never label skipped tests as passed. Real-device-only checks go in README "Test status".

## Release process

1. Update `CHANGELOG.md`, bump `appVersionName`/`appVersionCode` in `gradle.properties`.
2. Commit, push, wait for green CI.
3. `git tag vX.Y.Z[-suffix] && git push origin vX.Y.Z[-suffix]` → `release.yml` runs tests/lint,
   builds with the release key from Actions secrets, verifies the certificate against
   `signing/release-cert-sha256.txt`, checks no permissions, publishes `aa-server-control.apk` +
   `.sha256`. Tags containing `-` are published as pre-releases.
4. Never commit keystores, passwords or tokens. Never force-push. Never print secrets.

## Security boundaries

The accessibility package filter is application code, **not** an OS sandbox; the service still has
the technical ability to read window content. Keep the code small, auditable and documented.
Do not weaken Android protections (restricted settings, keyguard, Advanced Protection).
Do not mark the service `isAccessibilityTool="true"` — it is not an assistive tool.
