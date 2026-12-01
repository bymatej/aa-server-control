# Changelog

All notable changes are documented here. Versions follow [Semantic Versioning](https://semver.org/);
a `-beta.N` suffix marks a pre-release that has not been validated on a real phone yet.

## [Unreleased]

## [0.2.0-beta.1] - 2026-12-01

First buildable, signed release of the prototype. Built and tested on CI emulators only.

### Added
- Gradle wrapper (Gradle 9.6.1, pinned SHA-256), Android Gradle Plugin 9.5.3, compile/target SDK 37 (Android 17), min SDK 26.
- Single bounded `CommandEngine` shared by app, widget, tile and routine launcher: one request at a time,
  settle delays, overflow-open cap, stale-menu detection, label-recognition timeout, 20 s hard limit.
- Testable `MenuReader` with package check before every read, bounded traversal (400 nodes, depth 32)
  and verified-ancestor clicks (max 5 hops).
- Polished main screen (light/dark, dynamic color on Android 12+, edge-to-edge insets, 48dp+ targets,
  live-region status, progress, actionable errors, language warning), privacy/troubleshooting help.
- Compact one-button "Restart AA" widget in addition to the resizable Restart/Start/Stop widget.
- "AA Restart" routine launcher is now a really disabled component until opted in.
- Adaptive launcher icons and a dedicated tile icon (original artwork).
- 59 JVM unit tests, 18 instrumentation tests, manifest policy tests, CI with emulator matrix
  (API 26/31/34/37), tag-triggered signed release with certificate pinning and SHA-256 checksum.
- README, AGENTS.md (+ CLAUDE.md symlink), MIT LICENSE, this changelog.

### Changed
- **Accessibility is optional.** Without it, every button/widget/tile/routine opens Android Auto
  settings and shows exactly what to tap ("manual mode", `MANUAL_MODE` result) instead of failing.
- Android Auto settings are opened via `com.android.settings.action.IA_SETTINGS`, falling back to
  Android Auto's exported `com.google.android.projection.gearhead.SETTINGS` (both verified on 18.1).
- Fixed: Routines switch could desynchronise from the launcher component state.
- Return to the app after a command started from the app (own activity only, no global actions).
- Results are stored as codes with command, origin and timestamp; legacy free-text results are ignored.
- Accessibility config narrowed: only window-state events, no view-id reporting.

### Removed
- Standalone `tests/run.sh` (its test cases now live in `app/src/test`).

## [0.1.0] - 2026-12-01

Uncompiled Java prototype (`dev.local.aaswitch`). Never released.
