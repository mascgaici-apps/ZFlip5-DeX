# ZFlip5-DeX

**应用界面语言：简体中文。**

Independent DeX extension for Galaxy Z Flip 5 (SM-F731N). It must coexist with Cover OS without modifying its app center, shortcut bar, Dock, multitasking UI, or other cover-screen features.

## Status
Milestone 0: independent Android Java project, Android SDK 36, Shizuku API, read-only compatibility diagnostics. No system settings are changed. No root, bootloader unlock, firmware flashing, or system partition changes.

## Upstream
Technical reference: https://github.com/Vedjamkar/flipex
The upstream repository currently exposes no LICENSE file. This repository does not copy or redistribute upstream source files without an explicit license or permission. It begins an independent compatibility implementation based on public Android / Shizuku behavior.

## Build
JDK 17 and Gradle 9.3.1 or compatible. Run: gradle :app:assembleDebug

GitHub Actions uses the existing organization secrets SIGNING_KEYSTORE_BASE64, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS, and SIGNING_KEY_PASSWORD. Secrets are never committed.

## Safety boundary
DeX remains an opt-in independent extension. Any future setting mutation must snapshot exact prior values and restore them on stop, unplug, crash, or restart. Initial build is read-only.
