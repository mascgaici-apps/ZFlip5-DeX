# FlipEx compatibility port plan

## Source and licensing
Reference: https://github.com/Vedjamkar/flipex
The upstream README describes a Java Android app using Shizuku 13.1.5, Android SDK 36, and Java 17. No LICENSE file was discoverable when inspected. This repository therefore does not copy upstream implementation files unless the author grants permission or adds a license that clearly permits the intended use.

## Target
- Galaxy Z Flip 5 SM-F731N
- Android 16 / One UI 8.5
- External HDMI/DisplayPort display
- Shizuku; no root

## Isolation contract
- Separate Android app and Git repository.
- No Cover OS source, resources, package IDs, or settings are modified.
- Cover OS app center, shortcut bar, Dock, multitasking, wallpaper, gestures, and touch handling remain outside this project's ownership.
- DeX is opt-in and intended for the external display only.

## Milestones
### M0 — project foundation (current)
Java app, SDK 36, Shizuku dependency, read-only diagnostics, CI signing. No setting mutations.

### M1 — device capability probe
Identify actual Samsung DeX launcher package and activities; capture display IDs/modes, One UI version, relevant settings, Shizuku shell access, and mirror/extended-display state.

### M2 — session controller
Snapshot each setting before changing it. Apply only the minimum required desktop-mode settings. Keep a durable session journal and restore exact prior values on stop, unplug, crash, or next launch. Never reset unrelated settings or blindly write stock defaults.

### M3 — external desktop
Start Samsung's preinstalled SecondaryLauncher on the external display. Validate window decorations, taskbar, density, keyboard routing, and mouse routing. Keep phone cover display and Cover OS independent.

### M4 — cover-screen trackpad (optional)
Separate module; verify MultiStar / Launcher Widget support. Do not take over Cover OS home or existing gestures.

### M5 — integration assessment
Only after standalone tests pass, consider a one-way launch intent from Cover OS. No shared UI code or runtime coupling.

## Known risk
FlipEx marks One UI 8.5 support experimental because Android 16 QPR2 changed external-display behavior. The first test must be read-only; do not assume HDMI extended desktop works.
