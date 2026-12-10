---
description: Build a no-root Android game booster APK
agent: build
---

Create an Android game booster app and build an installable debug APK.
App name (use "GameBoost" if empty): $ARGUMENTS

## Stack
- Kotlin, Jetpack Compose, Gradle wrapper, minSdk 26, latest stable SDK and libraries (verify versions, do not guess).
- Work in a new `gamebooster/` folder. No ads, analytics or remote servers.

## Platform limits (respect these, never fake a feature)
- No root. The core app must work WITHOUT Developer Options.
- On Android 14+, `killBackgroundProcesses()` cannot kill other apps.
- An app cannot directly cool the CPU or battery.
- This is not ExitLag: there are no relay servers, so do not claim lower ping from rerouting.
- No fake "RAM freed", "FPS boost" or "temperature reduced" numbers.

## Features
1. **Game list**: pick games from launchable apps (use `<queries>` for MAIN/LAUNCHER, not QUERY_ALL_PACKAGES). A "Boost & Play" button starts a session and launches the game.
2. **Network focus** (local `VpnService`): exclude the selected game with `addDisallowedApplication`, route all other IPv4 and IPv6 traffic into the tunnel and drop it. Also exclude this app, Google Play services and Play Games by default, plus a user-editable allow list (chat, voice). Request VPN consent, run as a foreground service with the correct type, and warn that other VPNs will disconnect and blocked apps will not receive messages.
3. **Close apps**:
   - Default: a guided list that opens each chosen app's system App Info screen so the user can tap Force stop.
   - Below Android 14 only: also offer `killBackgroundProcesses()`.
   - Optional "Advanced mode" using Shizuku (needs Developer Options and wireless debugging): run `am force-stop` through a Shizuku UserService, only on apps the user ticked. Never stop system apps, the launcher, keyboard, Shizuku, this app or the game. The app must work fully if Shizuku is absent.
4. **Do Not Disturb** during the session, if the user grants access.
5. **Heat monitor**: battery temperature, thermal status (API 29+) and thermal headroom (API 30+, poll every 10s, handle NaN and unsupported devices). When hot, notify with advice: lower game graphics and FPS, reduce brightness, stop charging, remove the case.
6. **Ping test**: TCP connect time and jitter to a user-entered host, before and during a session.
7. **Restore**: "Stop boost" (in app and notification) closes the VPN and restores the previous DND state. Recover cleanly if the app is killed. Explain that force-stopped apps stay stopped until reopened.

## Build and verify
1. Check for JDK and Android SDK (`java -version`, `$ANDROID_HOME`). If missing, show what is needed and ask before installing. If it cannot be installed, add a GitHub Actions workflow that builds the APK.
2. Add unit tests for the exclusion list and protected-package logic.
3. Run `./gradlew test lint assembleDebug` and fix errors until it passes.
4. Report the APK path (`app/build/outputs/apk/debug/app-debug.apk`) only if the file exists.
5. Write a short README: install steps, permissions and why, Shizuku setup, limits, and what was NOT tested on a real device.
