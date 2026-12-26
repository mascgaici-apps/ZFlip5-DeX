# First device test — SM-F731N

1. Install the CI APK without uninstalling or changing Cover OS.
2. Open ZFlip5 DeX and record device/build information.
3. Start Shizuku and grant the app permission.
4. Connect the USB-C video adapter and external monitor.
5. Record display count, IDs, names, dimensions, refresh rate, and state.
6. Confirm Cover OS remains usable on the cover screen.
7. Do not enable any desktop-mode setting from this initial build.

Collect the app report and these read-only commands:
- adb shell dumpsys display
- adb shell dumpsys window displays
- adb shell settings get global force_desktop_mode_on_external_displays
- adb shell settings get global dex_on_external_display
- adb shell settings get global mirror_built_in_display

Review diagnostics for personal information before sharing.
