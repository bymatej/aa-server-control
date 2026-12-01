# AA Server Control

Start, stop or restart the **Android Auto developer head unit server** from your phone with one tap:
an app, two home-screen widgets, a **Restart AA** Quick Settings tile, and an optional **AA Restart**
launcher for Samsung Modes and Routines.

Built for a Samsung Galaxy Z Flip6 that projects Android Auto over Wi-Fi Direct to an Android tablet
running Open Headunit, where the developer server sometimes stops answering and must be restarted.
It works on any phone where Android Auto shows the developer menu in English.

> **Not affiliated** with Google, Android Auto, Samsung or Open Headunit. "Android Auto" is a
> trademark of Google LLC.

> **Status: pre-release (`v0.2.0-beta.1`).** Built, unit-tested and emulator-tested on CI, signed
> with a stable release key. **Not yet validated on a real phone with Android Auto** — see
> [Test status](#test-status).

## What it does — and what it does not

- **Restart** = if the server is running: tap *Stop head unit server*, wait until the menu offers
  *Start*, tap *Start head unit server*, wait until the menu offers *Stop*. If it is stopped: only start.
- **Start / Stop** are idempotent: if the menu already shows the desired state, nothing is tapped.
- Success means **Android Auto's menu changed**. It is **not** a connection/health test of the server.
- It changes nothing else: no other Android Auto settings, pairings, Wi-Fi Direct, ordinary USB
  Android Auto, or the tablet. It does **not** reconnect Wi-Fi Direct.
- It cannot run while the phone is locked and does not bypass the lock screen.

### Two modes — accessibility is optional

| | **Manual mode** (default, no permissions) | **Automatic mode** (accessibility on) |
|---|---|---|
| What a button does | Opens Android Auto settings and tells you exactly what to tap in the ⋮ menu | Opens Android Auto settings and taps the ⋮ menu items for you, then confirms the result |
| Taps for a restart | ~4 (button, ⋮, Stop, ⋮, Start) | 1 |
| Setup | none | enable the accessibility service (Samsung: *Allow restricted settings*) |

Why is accessibility needed for one-tap? There is no documented, unprivileged API to start/stop the head
unit server; Google documents only the manual overflow-menu item
([DHU docs](https://developer.android.com/training/cars/testing/dhu)). On Android Auto 18.1 we also
checked every component Android Auto exposes to other apps: none controls the head unit server
(the exported "wireless projection" receivers are an undocumented, different connection mode).
Root, Shizuku or a PC with ADB could do it but are deliberately out of scope. So automatic mode uses a
narrow Accessibility Service — see [Security and privacy](#security-and-privacy) — and manual mode
works without it.

## How it works

```mermaid
flowchart LR
    subgraph Entry["You tap…"]
        APP["📱 App<br/>Restart · Start · Stop"]
        W["🧩 Widget 3×2<br/>Restart · Start · Stop"]
        WC["🔲 Compact widget<br/>Restart"]
        T["⚡ Quick Settings tile<br/>Restart AA"]
        R["🔁 AA Restart launcher<br/>(Samsung Routines, opt-in)"]
    end

    APP & W & WC & T & R --> CHK{"Unlocked?<br/>Android Auto present?<br/>Not busy?"}
    CHK -- no --> ERR["❌ Clear error message<br/>nothing tapped"]
    CHK -- yes --> MODE{"Accessibility on?"}
    MODE -- "no (manual mode)" --> MAN["Open Android Auto settings<br/>+ hint what to tap in ⋮"]
    MODE -- "yes (automatic)" --> AA["Open Android Auto settings"]
    AA --> MENU["Tap ⋮ More options"]
    MENU --> SEEN{"Menu shows"}
    SEEN -- "Stop head unit server<br/>(running)" --> STOP["Tap Stop → wait for Start"]
    STOP --> START["Tap Start → wait for Stop"]
    SEEN -- "Start head unit server<br/>(stopped)" --> START
    START --> OK["✅ Menu confirms server enabled"]

    classDef ok fill:#1b5e20,color:#fff,stroke:#1b5e20
    classDef bad fill:#8b1a1a,color:#fff,stroke:#8b1a1a
    class OK ok
    class ERR bad
```

Restart is shown above; Start and Stop do only their half and tap nothing if the menu already shows
the wanted state. Every run is capped at 20 s and stops if the phone locks or another app comes to
the front.

### Main screen layout

```mermaid
flowchart TB
    H["<b>AA Server Control</b><br/>Start, stop or restart the Android Auto developer head unit server"]
    S["<b>Status card</b><br/>Accessibility: ready / setup required<br/>Last result + command, source, time<br/><i>menu result, not a connection test</i>"]
    B1["<b>Restart server</b>"]
    B2["Start"] ~~~ B3["Stop"]
    Q["<b>QUICK ACCESS</b><br/>Add home-screen widget · Add Quick Settings tile<br/>☐ Enable AA Restart launcher for Routines"]
    X["<b>SETUP AND HELP</b><br/>Android Auto settings · Accessibility settings<br/>App info (restricted settings) · Privacy and troubleshooting"]
    H --> S --> B1 --> B2
    B1 --> B3
    B2 & B3 --> Q --> X

    classDef primary fill:#006B54,color:#fff,stroke:#006B54
    classDef secondary fill:#D6E4EE,color:#102330,stroke:#C2CFD8
    class B1 primary
    class B2,B3 secondary
```

Light and dark themes, dynamic color on Android 12+, large touch targets, scalable text, edge-to-edge
and foldable-safe insets. Design source of truth: [`design/DESIGN.md`](design/DESIGN.md).

## Requirements

| | Requirement |
|---|---|
| Phone | Android 8.0+ (API 26) to *install*. Android Auto itself has its own, higher and changing minimum — check [Google's requirements](https://support.google.com/androidauto/answer/6348029). Real use needs a phone where Android Auto is supported. |
| Android Auto | Installed/enabled, **developer mode on** (Android Auto settings › tap *Version* repeatedly), and Android Auto showing **English** labels. |
| Permission | None. Optional: enable **AA Server Control (Android Auto only)** under Accessibility for one-tap automatic mode. |
| Phone state | Unlocked, screen on, preferably parked. |

**Localization limit:** the app matches Android Auto's English labels *Start head unit server*,
*Stop head unit server* and *More options*. In another language commands fail safely (nothing in the
menu is tapped) after about 6 seconds with "Head unit server menu not found". Android Auto exposes no
stable resource IDs for these items, so labels are the only dependable selector.

## Install

You only need **ADB** (from Android Platform-Tools) to install from a PC — no Android Studio, SDK or
Gradle. Or download the APK on the phone directly.

### Option A — from the GitHub Release, via USB (Linux/Ubuntu)

```bash
# Only if adb is missing (Ubuntu/Debian). Alternative: Google's official Platform-Tools zip.
sudo apt update && sudo apt install -y adb
adb version

mkdir -p aa-server-control-apk
gh release download v0.2.0-beta.1 --repo bymatej/aa-server-control \
  --pattern 'aa-server-control.apk*' --dir aa-server-control-apk
(cd aa-server-control-apk && sha256sum -c aa-server-control.apk.sha256)

adb devices -l        # phone must show as "device" (not "unauthorized"/"offline")
adb install -r aa-server-control-apk/aa-server-control.apk
```

Without `gh`:

```bash
mkdir -p aa-server-control-apk && cd aa-server-control-apk
curl -fLO https://github.com/bymatej/aa-server-control/releases/download/v0.2.0-beta.1/aa-server-control.apk
curl -fLO https://github.com/bymatej/aa-server-control/releases/download/v0.2.0-beta.1/aa-server-control.apk.sha256
sha256sum -c aa-server-control.apk.sha256
```

Several devices attached? Use `adb -s SERIAL install -r …` with the serial from `adb devices -l`.

**USB debugging on the phone:** Settings › About phone › Software information › tap *Build number*
7×; then Settings › Developer options › *USB debugging* on. Connect a data-capable cable, unlock,
accept the *Allow USB debugging?* RSA prompt. `unauthorized` = prompt not accepted (re-plug, or
Developer options › *Revoke USB debugging authorizations*); `offline` = re-plug / `adb kill-server`.

**`INSTALL_FAILED_UPDATE_INCOMPATIBLE`** means an installed copy was signed with a different key
(e.g. an older debug build). Updating is impossible; you would have to uninstall that copy first,
which deletes its (tiny) settings. Decide yourself — nothing does this automatically.

### Option B — on the phone

Open the [Releases page](https://github.com/bymatej/aa-server-control/releases) in the phone's
browser, download `aa-server-control.apk`, open it and allow *Install unknown apps* for the browser
when asked. Compare the SHA-256 if you can.

### Verify the signature (optional)

Release APKs are signed with one stable key; its certificate SHA-256 is pinned in
[`signing/release-cert-sha256.txt`](signing/release-cert-sha256.txt)
(`459c9c83…87539117`). With SDK build-tools: `apksigner verify --print-certs aa-server-control.apk`.

## Setup on the phone

1. **Android Auto developer mode:** open Android Auto settings (button *Open Android Auto settings* in
   the app, or Settings › Connected devices › Android Auto), tap *Version* about 10 times, confirm.
   The ⋮ menu should now contain *Start head unit server*.
2. **Optional — automatic mode via accessibility.** Skip this to use manual mode. In the app tap *Open Accessibility settings* › Installed apps ›
   **AA Server Control (Android Auto only)** › on.
   *Samsung / Android 13+ "Restricted setting":* for sideloaded apps Android greys this out. Only for
   this app you trust: *Open app info (restricted settings)* › ⋮ › **Allow restricted settings**,
   confirm, then enable the service again. Do not disable other protections. With Android's
   *Advanced Protection* turned on, non-assistive accessibility services are blocked entirely.
3. Tap **Restart server** in the app (phone unlocked). Android Auto settings opens, the ⋮ menu is
   operated automatically, then the app comes back with the result. The ⋮ menu may remain open after
   widget/tile use — tap outside it.

### Widget, tile, Routines

- **Widget:** *Add home-screen widget* in the app, or long-press home › Widgets › AA Server Control.
  Two widgets: full (Restart/Start/Stop + last result) and compact (Restart only). No periodic refresh.
- **Quick Settings tile:** *Add Quick Settings tile* (Android 13+ shows a system prompt) or edit Quick
  Settings and drag in **Restart AA**. When locked, the system asks you to unlock first.
- **Samsung Modes and Routines:** enable *"AA Restart" launcher* in the app. A separate **AA Restart**
  icon appears. In Modes and Routines create a routine, choose your trigger (e.g. *Bluetooth device
  connected*), action **Open an app › AA Restart** (not "AA Server Control"). Routines may not run or
  may be blocked while the phone is locked; this is **not** unattended automation. While enabled, any
  app could launch AA Restart (it can only request Restart). Turn it off when unused — the icon is
  really removed (component disabled).

## Troubleshooting

| Message | What to do |
|---|---|
| Opened Android Auto settings for manual control | Manual mode: tap ⋮ › *Start/Stop head unit server* as the message says, or enable accessibility for one-tap. |
| Phone is locked or the screen turned off | Unlock and retry. Nothing further was tapped. |
| Android Auto settings could not be opened | Android Auto missing/disabled. Use *Open Android Auto settings* to check. |
| Head unit server menu not found | Enable developer mode; switch Android Auto to English. |
| Another app came to the front | The command was cancelled on purpose. Retry without switching apps. |
| The menu did not confirm the change | Check the ⋮ menu manually; Android Auto may have shown a dialog. |
| Unexpected menu / tap not accepted | Android Auto UI changed. Check manually; please open an issue. |
| A server command is already running | Wait ≤ 20 s; requests are never queued or retried. |
| Tablet still doesn't connect | Restart the tablet app and check Wi-Fi Direct — this app does not manage it. |

## Security and privacy

- **No permissions at all** in the manifest: no Internet, analytics, ads, location, Bluetooth,
  contacts, microphone, notification access, overlay, clipboard or storage. Backup disabled.
- **Accessibility, narrowly:** events only from `com.google.android.projection.gearhead` (and ignored);
  the app acts only during a command you started; it checks the package of the active window and
  of every node *before* reading it, skips foreign subtrees, verifies every ancestor before a tap,
  caps traversal (400 nodes / depth 32), uses no gestures, no global Back/Home, no screenshots, and
  logs nothing.
- **Residual privilege (honest disclosure):** this filtering is application code, **not an
  OS-enforced sandbox**. Android grants any enabled accessibility service the *technical* ability to
  read window content. Review the code (it is small) before enabling, and disable it whenever you like.
- **Exported components:** launcher activity; *AA Restart* (disabled until opt-in, ignores all intent
  data, Restart only); the accessibility and tile services (bindable only by the system). Widget/tile
  PendingIntents are explicit and immutable. Policy is enforced by tests.
- **Power:** no polling, jobs, alarms or wakelocks while idle; a command polls every 250 ms for at most
  20 s. Android may keep the enabled service bound; idle battery impact has **not** been measured.
- **Network exposure:** the head unit server itself listens on the network while running. Stop it when
  not needed, especially on untrusted Wi-Fi. This app cannot see or test it.
- Not tested with other head units (e.g. the "Espace" car's USB Android Auto) — verify separately.

## Test status

| Area | Status |
|---|---|
| JVM unit tests (59): Start/Stop/Restart from both states, stale menu, ambiguous/duplicate items, failed click, timeouts, concurrency, cancellation, lock, foreground change, package filtering, traversal/click bounds, lifecycle, input parsing, manifest/accessibility/widget policy | ✅ pass locally and on CI |
| Lint (AGP 9.5.3, `abortOnError`) | ✅ no issues |
| Instrumented tests (18) — ✅ 18/18 locally on Android 17 (API 37, google_atd emulator): main screen, actionable failure without Android Auto, routine opt-in really toggles the component, forged/invalid trampoline extras, tile registration/protection, immutable PendingIntents, widget rendering, installed-manifest permission/export policy | CI emulator matrix API 26/31/34 (google_apis) and 37 (google_atd) — see the latest [CI run](https://github.com/bymatej/aa-server-control/actions/workflows/ci.yml) |
| Release APK signature + certificate pin + no permissions | ✅ verified in the release workflow |

**Not yet tested (real device required):** the actual Android Auto menu on a Galaxy Z Flip6 (labels,
popup behaviour, timing), Start/Stop/Restart from app/widget/tile/routine, restart of a stale
session with Open Headunit, tile unlock prompt, Samsung restricted settings flow, Samsung Routines,
One UI widget rendering, locked-phone failure, battery impact, ordinary USB Android Auto unaffected.
Android Auto is not installed on CI emulators, so automation itself is covered only by unit tests
with a behavioural fake of the Android Auto screen.

### Device smoke test (please report results in an issue)

1. Developer mode + accessibility enabled (setup above); English Android Auto.
2. App: Stop → result "disabled"; Stop again → no tap, "disabled"; Start → "enabled"; Restart → "enabled".
3. Widget and compact widget: same three actions; last result updates on the widget.
4. Tile: Restart AA unlocked; then lock the phone, tap the tile → system unlock prompt, then runs.
5. Restart while the tablet is stuck on "securing connection"; then reconnect the tablet.
6. Lock the phone mid-command → "Phone is locked"; switch apps mid-command → "cancelled".
7. Routines: enable AA Restart, create the routine, trigger it while unlocked (and note locked behaviour).
8. In the other car, check ordinary **USB Android Auto** works with the server stopped and running.

## Build from source

Requirements (build only): JDK 17+ (21 recommended), Android SDK command-line tools with
*platforms;android-37.0* (build-tools are fetched automatically). Android Studio optional.

```bash
git clone https://github.com/bymatej/aa-server-control.git && cd aa-server-control
echo "sdk.dir=$HOME/Android/Sdk" > local.properties      # or export ANDROID_HOME
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk (debug key: cannot update a release install)
```

Toolchain: Gradle 9.6.1 wrapper (checksum-pinned), AGP 9.5.3, compileSdk/targetSdk 37 (Android 17),
minSdk 26. Release builds are produced only by the tag-triggered workflow with the maintainer's key.

**Updating:** install a newer release APK over the old one (`adb install -r …`); settings are kept as
long as the signing key is the same (all GitHub releases use the same key).

## Contributing

Issues and pull requests are welcome. Read [`AGENTS.md`](AGENTS.md) (architecture, invariants, commands
— also used by AI assistants via the `CLAUDE.md` symlink). Keep the scope narrow, add unit tests for
any behaviour change, keep lint clean, never weaken the security boundaries, and never mark untested
device behaviour as tested. Changes are listed in [`CHANGELOG.md`](CHANGELOG.md).

## License

[MIT](LICENSE) © 2026 bymatej.
