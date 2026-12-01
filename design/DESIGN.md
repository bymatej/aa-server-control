# AA Server Control — product and UI design

## Purpose
A native, small, local-only phone utility to operate the Android Auto developer head unit server. It is not a head unit, Wi-Fi Direct manager, media player, or replacement for Android Auto. The primary user has a Galaxy Z Flip6 and an Android tablet running Open Headunit. No Google or Open Headunit affiliation.

## Design direction
Material-style native controls; modern, restrained, high-contrast, no unnecessary animation, large touch targets (48dp minimum). Support light and dark system themes, dynamic color where practical, larger fonts, edge-to-edge insets, TalkBack, portrait/landscape, and narrow foldable layouts. Use system typography and standard semantic roles. No branded Google artwork or external images. A simple server/refresh adaptive icon is sufficient.

Dark palette reference: background #121820, surface #17232E, primary #80D6BA, primary text #10251E, secondary text #B7C9D7, secondary button #304657. Use semantic theme resources and verify accessible contrast in both themes. Do not hardcode white text on a light theme.

## Main screen

```
 AA Server Control                       [settings]
 Control the Android Auto developer server

 Accessibility: Ready / Setup required
 Last result: [confirmed / unknown / failed + time]
 [             Restart server              ]  primary
 [       Start       ] [       Stop        ]  secondary

 QUICK ACCESS
 [ Add home-screen widget ]
 [ Add Quick Settings tile ]
 [ ] Enable AA Restart for Samsung Routines

 SETUP & HELP
 [ Open Android Auto settings ]
 [ Open Accessibility settings ]
 [ Privacy and troubleshooting ]
```

Restart is the primary one-tap command, not a toggle. Stop/start are idempotent. Explicitly label the last observed menu state and timestamp, not live server health. Display progress during a bounded command; disable conflicting actions; show clear actionable failures (locked phone, unavailable Android Auto, accessibility not enabled, developer menu missing, language unsupported, timeout, cancelled). Manual settings access must work without the service. Return to a predictable screen only via safe app navigation; do not inject global Home/Back events. No blind taps.

## Home-screen widget

```
 AA Server Control
 [             Restart AA              ]
 [       Start      ] [      Stop      ]
 Last result: unknown / confirmed / failed
```

Resizable where useful, usable on One UI, widget buttons accessible and independently functional. Prefer an optional compact restart-only widget if easy. Do not make a status indicator imply server reachability. No periodic widget refresh or background server polling; update when a command completes or widget is placed.

## Quick Settings tile
Momentary action `Restart AA` with a server/refresh icon. Tapping while locked may request standard system unlock; never bypass keyguard. Use platform-version-specific tile launch APIs. No persistent toggle state representing unverified server health.

## Routines
Optional `AA Restart` launcher entry, disabled by default (ideally actual component enable/disable). Document Samsung Modes and Routines > Open an app. User selects their own trigger, e.g. Bluetooth device connected. Do not promise fully unattended or locked-phone execution. If exported, reject arbitrary commands/parameters and disclose that another app may launch the opted-in entry.

## Security and power constraints
No network/Internet, analytics, advertising, Bluetooth/location, notification-reading, overlay, root, Shizuku, privileged shell, screenshots, clipboard, or gesture injection. A narrowly coded Accessibility Service may be necessary: Android Auto package filter, verify actual active root and each node/ancestor package before reading or clicking, operate only on explicit commands, fail closed, do not inspect other windows. Filtering is not an OS-enforced sandbox. No idle polling, wakelocks, periodic jobs or persistent health monitor. Never defeat Android restricted settings or keyguard. Never change Android Auto developer preferences or existing vehicle pairings.

## Acceptance
Native main screen, widget and tile operate the same bounded state machine; reliable error feedback; no false success; no crash or unintended input when another app is active. Test minimum supported API and latest stable API; actual Android Auto UI needs real phone validation. Treat mockups as design references, not proof of implementation.

## Implementation notes (v0.2.0-beta.1)
- Framework-only UI (no AppCompat/Material libraries): `Theme.Material` light/night with semantic color tokens in `res/values*/colors.xml`; dynamic color (Android 12+) only for primary/secondary-container tone pairs that keep ≥4.5:1 contrast.
- Light palette: background #F4F7F9, surface #FFFFFF, on-surface #121820, primary #006B54 on #FFFFFF. Dark palette as above.
- Main screen follows the wireframe; "settings" icon omitted (setup section covers it). Added "Open app info" for Samsung restricted settings and a language warning when the phone language is not English.
- Two widgets: full (Restart/Start/Stop + last result) and compact restart-only. Both redraw only when placed or when a command finishes.
- Tile icon and adaptive launcher icons are original vector artwork; "AA Restart" uses a distinct restart-arrow icon.
- `design/IMPLEMENTATION-BRIEF.md` is the original task brief, kept for history.
