# Dominant Booster app

A no-root Android game booster built with Kotlin and Jetpack Compose. Everything
runs locally on the phone: no ads, no analytics, no remote servers and no Shizuku
requirement. The launcher name and icon come from **Dominant Booster** /
`Angels.png`.

## What changed in this revision

- Version **1.7 (versionCode 8)** — network focus now warns that it is not a
  battery saver: blocked apps retrying connections can add heat and battery
  drain, strict mode can make that worse, and the heat notification suggests
  turning focus off when the phone is hot. Network focus is now off by default
  for new installs; existing saved settings are unchanged.
- Version **1.6 (versionCode 7)** — network focus now explains why Messenger,
  Facebook and other push notifications can still arrive while their own internet
  is blocked (Google Play services stays allowed), and adds an optional **strict
  mode** that also blocks Google Play services. Strict mode stops Google push but
  warns that game Google sign-in, Play Games and purchases may fail. Turning focus
  or strict mode on during a live session is now reported as taking effect on the
  next boost.
- Version **1.5 (versionCode 6)** — Private DNS **Apply now** is now
  **Apply temporarily**: it overrides the device-wide setting only while the app
  is open or a boost session runs, and closing the app restores the previous
  Automatic, Off or hostname setting. The DNS card shows when the temporary
  override is active.
- Version **1.4 (versionCode 5)** — the home screen is now a fixed dashboard that
  does not scroll. The MLBB card's **Game / Focus / DND / DNS** chips each open a
  bottom-sheet modal for that setting, and the **gear at the top right** opens a
  single sheet with every card and tool. MLBB mode remains a real toggle and
  still turns itself off when the app closes.
- Version **1.3 (versionCode 4)** — the **Boost & Play** action now sits centered
  directly under the MLBB card, and MLBB mode is a real toggle that turns itself
  off when the app closes. This build also includes the lighter work from 1.2:
  session-scoped DND, lazy icon decoding, no idle heat polling, rate-limited
  tidies and a 30-second session heat interval.
- The dashboard now detects **installed games automatically** (Android's game
  category plus known game publishers) and shows them as a game row when the app
  opens. "Browse all apps" is still there for anything the detector misses.
- Every setting card has a **? help button** explaining what happens when the
  toggle is on/off, including what keeps working while the app is in the background.
- **Shizuku was removed.** Background-process control is now the honest Android
  route: guided App info -> Force stop, the legacy kill below Android 14, and a
  shortcut to **Developer options -> Background process limit**. The app also
  offers the one-time battery-optimization exemption so the foreground service
  survives when the app is closed.
- **Ping test has more options:** TCP or ICMP (best effort), a **Test ping**
  button, **automatic port** (tries 443, 80, 53, 853, 22, 8080) or a manual
  port, 5/10/20 attempts, popular targets, and a result with resolved IP, average,
  min, max, jitter and loss.
- **Private DNS card** with a dropdown: Automatic, Off (bypass), Cloudflare,
  Cloudflare Family, Google, Quad9, Quad9 Unsecured, AdGuard, AdGuard Family,
  CleanBrowsing Family/Security, DNS.SB, LibreDNS, CIRA Canadian Shield,
  BlahDNS, Tiarap, NextDNS (custom) and any custom DoT hostname. WARP is
  explained as a separate VPN app, not a Private DNS hostname.
- **Lighter app:** lazy icon decoding, no idle heat polling, 30-second thermal
  reads during a session, a rate-limited tidy, and no per-package binder calls
  for stop targets. Icons are cached in a small LRU cache.
- App renamed to **Dominant Booster** and the launcher icon is generated from
  `Angels.png` (legacy mipmaps plus an adaptive icon for Android 8+).
- **Mobile Legends profile:** a gold dashboard card detects MLBB, selects it and
  turns on network focus, DND and the Cloudflare DNS preference. It is clearly
  labelled fan-made: no Moonton affiliation, no special server, no priority
  matchmaking and no guaranteed ping.
- **Ready check:** real free-RAM readings, this app's own cache clear, DND access
  verification and the legacy background stop. An optional aggressive mode also
  asks Android to stop other user apps on Android 13 and older. Android 14+
  ignores app-requested clears.
- **Run reports:** a local log of settings, session events, ping results and
  errors with Upload / Share / Save and optional auto-upload. Uploads go through
  a one-time Google Apps Script bridge into the **Dominant Booster App** Drive
  folder; a public Drive link alone is read-only.

## Compatibility

- **Android 7.0 (API 24) and newer.** Material3 requires 24; this is the widest
  current Compose build.
- Target SDK 36, compile SDK 37.2, build-tools 37.0.0.
- Version-specific features degrade instead of crashing:
  - **Private DNS:** Android 9 (API 28) and newer. Older versions show the
    requirement in the card.
  - **Thermal status:** Android 10+ (API 29); **thermal headroom:** Android 11+
    (API 30). Older phones show `Unavailable` for those metrics.
  - **Notification channels:** Android 8+; on 7.x the app uses the legacy
    notification path.
  - **Legacy `killBackgroundProcesses()`:** Android 13 and older. Android 14+
    hides it because the platform ignores it for other apps.
  - **Adaptive icon:** Android 8+; Android 7 uses the PNG mipmaps.
- `POST_NOTIFICATIONS` is requested only on Android 13+.
- No root and no Shizuku. The core app works without Developer Options; the
  optional Private DNS control and the background-process shortcut use the
  system's Developer options instead.

## Build

```powershell
$env:ANDROID_HOME = "D:\Android\Sdk"
.\gradlew.bat test lint assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/DominantBoosterApp.apk`.

## Install

1. Copy `DominantBoosterApp.apk` to the phone.
2. Allow installing unknown apps for the file manager/browser you use.
3. Install and open **Dominant Booster app**.
4. On the home dashboard, tap the **Game** chip on the MLBB card (or **Activate
   MLBB mode** if Mobile Legends is installed) to choose the game.
5. Tap **Focus**, **DND** or **DNS** on that card for a quick modal, or open the
   **gear at the top right** for every setting and tool.
6. Tap **Boost & Play** and grant VPN consent if network focus is on.
7. Run the **Ready check** from the gear sheet if you want the current free-RAM
   number and DND state.

The home dashboard is intentionally **not scrollable**: it shows the session
state, the MLBB profile card, the four chips and the centered Boost & Play
button. Everything else lives in the quick modals and the gear sheet.

The package id remains `com.gameboost` so this build can replace the previous
GameBoost debug install. The launcher label is `Dominant Booster app`.

## Permissions and why

| Permission | Why |
| --- | --- |
| `INTERNET` | TCP/ICMP ping test and the local VPN interface. |
| `ACCESS_NETWORK_STATE` | Reserved for connection checks; no remote calls are made. |
| `KILL_BACKGROUND_PROCESSES` | Legacy background-process stop, only offered below Android 14. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the session, VPN and stop action alive when the app is closed. |
| `POST_NOTIFICATIONS` | Ongoing session notification and heat advice. |
| `ACCESS_NOTIFICATION_POLICY` | Let the user grant DND access; the previous filter is restored on stop. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Optional prompt so the foreground service survives aggressive battery savers. |
| `WRITE_SECURE_SETTINGS` | Optional, granted once through ADB/Developer options, for the Private DNS card. Without it the app opens the system screen. |

Package visibility uses `<queries>` for launcher, home and input-method intents.
The app deliberately does **not** request `QUERY_ALL_PACKAGES`.

## Developer options (no Shizuku)

### Background processes

Android does not let one app force-stop another. For a system-wide limit:

1. Open **Developer options** from the Background processes card.
2. Open **Background process limit**.
3. Choose **At most 1 process** or **No background processes**.
4. This usually resets after a reboot. It applies outside the app, even when
   Dominant Booster is closed.

For individual apps, use the guided **App info -> Force stop** buttons. On
Android 13 and older there is also a legacy background kill button.

### Private DNS control

1. Enable **Developer options** and **USB debugging**.
2. Connect the phone to a computer and run once:

   ```bash
   adb shell pm grant com.gameboost android.permission.WRITE_SECURE_SETTINGS
   ```

3. Reopen Dominant Booster. The Private DNS card can now apply the selected
   provider directly.
4. **Apply temporarily** overrides the device-wide setting only while the app is
   open or a boost session runs. Closing the app (Back or swipe away) restores
   the previous Automatic, Off or hostname setting. **Restore** does the same
   immediately.

Without the ADB grant, **Apply temporarily** copies the DoT hostname to the
clipboard and opens the system Private DNS screen so it can be pasted under
**Hostname**. Changes made by hand on that screen are not tracked by the app.

### Network focus (local VPN)

Network focus runs only during a boost. It establishes a local VPN with routes
for all IPv4/IPv6 traffic and excludes this app, the selected game, the allow
list and, by default, Google Play services/Play Games. Excluded apps bypass the
tunnel; every other app's packets enter the tunnel, which the app never reads,
so their direct connections are dropped. Nothing is forwarded to a server.

This is **not a notification blocker**. Messenger, Facebook and other apps can
still show push notifications because those are delivered by Google Play
services, which stays allowed so the game's Google sign-in and Play Games keep
working. Notifications posted before focus started also remain in the shade.

**Strict: block Google push too** additionally drops Google Play services and
Play Games. That stops Google-delivered push, but it can break Google sign-in,
Play Games and in-app purchases; it is off by default and applies on the next
boost. Apps that receive push through an OEM service may still notify.

Changing focus or strict mode during a running boost updates the saved setting,
but the VPN is built when the session starts; stop the boost and tap **Boost &
Play** again to apply it immediately. Toggle the switch only between sessions if
you want the saved state and the running tunnel to match.

Network focus is **not a battery optimizer**. It only drops other apps' data
traffic; it does not stop their processes or alarms. Apps that keep retrying
connections can wake the radio more often, so on some phones focus adds heat and
battery drain instead of saving power. Strict mode can make that worse because
Google Play services retries too. Use focus only when you actually want those
apps offline, and turn it off if the phone runs hot. Network focus is now off by
default for new installs; the MLBB profile still enables it.

## Mobile Legends profile (fan-made)

The gold card on the dashboard detects `com.mobile.legends` and the Vietnam
variant `com.vng.mlbbvn`. One tap:

- selects the installed MLBB game;
- turns on network focus (the game itself is always outside the local VPN);
- turns on Do Not Disturb (if access is missing the boost is blocked and the app
  opens the DND access screen);
- selects Cloudflare Private DNS, and enables DNS auto-apply only when the
  one-time `WRITE_SECURE_SETTINGS` grant exists;
- leaves your close and allow lists untouched.

The card button is a **toggle**. Tapping **MLBB mode ON · tap to turn off** resets
network focus, DND and the DNS preference back to their neutral values (the
selected game and your lists are kept). **Closing the app turns MLBB mode off
too**, including on Back, swipe-away from recents, and the finish path.

It does **not** change MLBB graphics, accounts, servers or matchmaking. It is not
affiliated with Moonton, has no "special connection", priority queue, relay or
guaranteed lower ping. The TV-style label is a local preset name, not a
partnership. MLBB's own network indicator is the source of truth for match ping.

The profile's help dialog also lists in-game advice the app cannot apply:
stable Wi-Fi 5 GHz or mobile data, a graphics/FPS level the phone can hold
without heating, no charging while hot, and a thin case.

## Ready check and RAM clearing (honest)

Android has no API that lets a normal app "maximize" or free another app's RAM.
The ready check therefore does only things that really work:

- reads the real `ActivityManager.MemoryInfo` values before and after;
- clears **only this app's** cache and reports the exact size;
- safe mode asks the system to stop the apps on your close list;
- optional **aggressive RAM clear** asks the system to stop every launchable user
  app except the selected game, the network allow list and protected packages
  (this app, launcher, keyboard, system apps). It runs before a boost or from the
  button, never just from opening the app;
- verifies DND access and refuses to start a session with DND enabled if access
  is missing;
- runs once when the app opens (toggle) and before every boost, but automatic
  runs share a 5-minute cooldown; the explicit **Run ready check** button always
  runs the full tidy. This avoids killing apps twice in a row (opening the app,
  then boosting) and the restart churn that heats the phone.
- heat monitoring runs only during a session and reads sensors every 30 seconds,
  not a 10-second loop while the app sits idle.
- app icons are decoded lazily from a small cache instead of decoding every
  installed icon at startup, which was the largest CPU/RAM burst on app open.
- app-kill targets are checked against the already-loaded app list, avoiding one
  `PackageManager` binder call per package on the UI thread.
- while a session runs, the local VPN is the only always-on extra; when no session
  is active the app has no loop, sensor read or VPN running. If network focus
  itself makes the phone hot on a low-end modem, turn it off — blocked apps
  retrying connections can wake the radio, and the booster cannot prevent that.

The boost order is: ready check, then DND is applied synchronously, then the game
opens. That way a notification cannot cover the match while the app is still
starting the service.

DND is strictly session-scoped. Opening the app does not silence the phone.
Leaving the app to play the game keeps DND on because the session is running.
Exiting the app (Back, swipe from recents or the finish path) stops the session
and restores the previous filter; the service also restores it from
`onTaskRemoved`, so a swipe cannot leave the phone in DND.

Limits: `killBackgroundProcesses()` only requests a background stop, apps may
restart immediately, and **Android 14+ ignores it for other apps**. On 14+ the
card switches to guided mode (App info > Force stop, or Developer options >
Background process limit). Killing everything can also stop alarms, chats,
downloads or music until those apps restart, which is why aggressive mode is off
by default and warns about it. Free RAM is not a goal by itself: Android uses
spare memory as cache and reclaims it when needed.

## Run reports and Drive upload

The app keeps a rolling local log (`files/logs`) and writes reports to
`files/reports` (newest 30 kept). A report contains the Android version, device
model, app version, settings, detected games/packages, session state, memory,
last ping, heat reading, your note and the log. It never contains passwords,
keystrokes or message contents.

A public Google Drive folder link is **read-only**, so the app cannot upload to
it anonymously. The provided Apps Script is the write bridge; it runs as you and
only creates text files in that one folder.

### One-time bridge setup

1. Open <https://script.google.com> and create a new project.
2. Paste `tools/drive-upload.gs` into `Code.gs`. The folder id is already set to
   the **Dominant Booster App** folder.
3. Optional but recommended: set `TOKEN` to a long random string, then append
   `&token=YOUR_TOKEN` to the URL in step 6.
4. **Deploy -> New deployment -> Web app**.
   - Execute as: **Me**
   - Who has access: **Anyone**
5. Authorize, then copy the **`/exec`** URL (not `/dev`).
6. In the app: **Run report & improvements log -> Apps Script upload URL**,
   paste the URL.
7. Tap **Upload now** to verify. Enable **Upload automatically after each boost**
   to send one report when a session ends.

Fallbacks: **Share** opens the Android share sheet (pick Google Drive), and
**Save file** writes through the system picker so you can choose the folder
directly. **Open Drive folder** opens the shared folder.

Security: anyone who has the `/exec` URL can add a text file to that folder, so
keep the token private; the script cannot read or delete other Drive files.

Folder:
<https://drive.google.com/drive/folders/1XQHoH2zgjzBw5XvNaVfraAxOtjn4Njox>

## Honest limits

- No root. No Shizuku. Android 14+ still cannot force-stop other apps from a
  normal app; the Developer options limit and App info flow are the supported
  routes.
- An app cannot cool the CPU or battery. Dominant Booster only reports sensor
  values and gives advice.
- Network focus is not ExitLag: there are no relay servers, so it does not lower
  ping by rerouting. It only reduces competing traffic from other apps.
- Network focus is not a battery saver. Blocked apps can retry connections and
  wake the radio, adding heat and battery drain; strict mode can make it worse.
  It is off by default for new installs. Turn it off when the phone runs hot.
- No fake "RAM freed", "FPS boost" or "temperature reduced" numbers. Free RAM is
  read from `MemoryInfo`; clearing works only where Android honors it.
- The MLBB profile is a local preset. It is not affiliated with Moonton, has no
  special server or priority connection and cannot lower in-match ping.
- Reports are uploaded only when you tap Upload, Share, Save or enable
  auto-upload. The Apps Script `/exec` URL is a write secret; keep it private.
- The local VPN blocks apps by dropping their own connections. It does not stop
  push notifications delivered through Google Play services unless **strict
  mode** is on, and strict mode can break Google sign-in and Play Games. Only one
  VPN can be active, so another VPN disconnects.
- Force-stopped apps stay stopped until you open them again.
- Network focus excludes apps by package/UID. Apps sharing a UID with an excluded
  app also bypass the tunnel. A change to focus or strict mode takes effect on
  the next boost, not on the running tunnel.
- Private DNS **Apply temporarily** changes the whole phone only while the app is
  open or a boost session runs, then restores the previous setting. A wrong
  hostname can break DNS for every app until you restore it. The provider list is
  built in; any valid DoT hostname can be typed.
- ICMP ping is best effort and is blocked on many networks; TCP is more reliable.
- Thermal APIs vary by OEM and can report `Unavailable` or NaN; those values are
  shown as `—` rather than invented.

## What was NOT tested on a real device

This APK was built and verified with `test`, `lint` and `assembleDebug` on the
build machine. Still needs a real phone:

- Game auto-detection on OEM launchers and games that do not set a category.
- VPN consent, tunnel establishment, IPv6 exclusion and coexistence with another
  VPN.
- Private DNS writes on different OEMs, and the one-time ADB grant.
- DND grant, switching and restoration across OEM skins.
- Real battery/thermal values and heat notification behavior.
- Guided App Info force stop and the legacy kill below Android 14.
- MLBB detection (including regional packages) and the profile on a real install.
- Aggressive RAM clear on Android 13 and older, and the guided/no-op path on 14+.
- Apps Script upload, redirect handling and the optional token.
- Share/Save of reports through the Drive app and the system file picker.
- Process death / service restart recovery and notification stop action.
