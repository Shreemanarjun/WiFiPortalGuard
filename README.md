# WiFi Portal Guard

[![Android CI](https://github.com/Shreemanarjun/WiFiPortalGuard/actions/workflows/android.yml/badge.svg)](https://github.com/Shreemanarjun/WiFiPortalGuard/actions/workflows/android.yml)
[![Website](https://img.shields.io/badge/website-wifiportalguard.shreeman.dev-7ce0a3?logo=googlechrome&logoColor=white)](https://wifiportalguard.shreeman.dev)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

**Website:** [wifiportalguard.shreeman.dev](https://wifiportalguard.shreeman.dev) — download the APK, screenshots
and the illustrated first-time install guide on one page.

A standalone Wear OS app that makes captive-portal Wi-Fi networks (such as Wifi Dabba) usable on a
watch. It keeps Wear OS from blacklisting those networks, lists nearby Wi-Fi networks, connects to
one with a password, verifies the internet and helps you sign in to the portal from your phone.

<p>
  <img src="docs/main.png" width="180" alt="Main screen" />
  <img src="docs/networks.png" width="180" alt="Network list" />
  <img src="docs/connect.png" width="180" alt="Connect screen" />
  <img src="docs/connected.png" width="180" alt="Connected and verified" />
</p>

## Why

Wear OS ships with `captive_portal_mode=2` (AVOID). When a watch joins a network that wants a
browser sign-in (mobile number + OTP portals like Wifi Dabba), Wear OS disconnects and permanently
blacklists the saved network:

```
NetworkSelectionStatus NETWORK_SELECTION_PERMANENTLY_DISABLED
mNetworkSelectionDisableReason NETWORK_SELECTION_DISABLED_NO_INTERNET_PERMANENT
```

The network stays saved, but tapping it in Settings does nothing and auto-join never retries it.
WiFi Portal Guard sets `captive_portal_mode=0` / `network_avoid_bad_wifi=0` and keeps it that way.

## Features

- **Portal guard** — applies the fix on launch, on direct boot, hourly as a backup, and **instantly**
  whenever anything touches the portal settings (`ContentObserver`). `GUARD ✓` on the main card shows
  it is active.
- **Network list** — scans Wi-Fi and lists nearby networks with signal bars, security type and a
  lock icon; the connected network is highlighted.
- **Connect with password** — tap a network, enter the password (SHOW/HIDE), and the app hands a
  Wi-Fi network suggestion to the system. Android asks once to allow WiFi Portal Guard; after that
  connections happen automatically. Supports Open, WPA2, WPA3, WPA2/WPA3 and OWE networks.
- **Hidden networks** — "+ Add hidden network" at the end of the list: type the SSID and password.
- **Verify** — the app probes `connectivitycheck.gstatic.com/generate_204` itself and reports
  **Internet OK**, **Sign-in required** (portal detected) or **No internet**. Re-check with VERIFY.
- **Sign in on phone** — when a sign-in portal is detected, **SIGN IN ON PHONE** opens the portal page
  in the paired phone's browser, then tap VERIFY.
- **Wrong password feedback** — authentication failures are caught from the supplicant state and
  reported as "Wrong password" instead of waiting for the timeout.
- **Saved networks** — the SAVED screen lists the networks this app saved; FORGET removes one.
- **Notifications** — a notification appears when the connected network needs portal sign-in or has
  no internet (checked hourly in the background and whenever the app verifies).
- **Wear OS tile** — shows the connection and internet state at a glance; tapping opens the app.
- **Standalone** — no phone app or cloud required.

## Requirements

- Wear OS 3+ (Android 11+). Tested on Wear OS 4 (Android 14), OPPO Watch.
- For a released APK: ADB access to the watch (USB charging cradle or wireless debugging).
- `WRITE_SECURE_SETTINGS` is a protected permission granted once from a computer over ADB
  (see the install steps). Without it the app still scans and connects; the GUARD chip shows
  `GUARD OFF` and can be fixed with the ADB command below.
- For building from source: JDK 17 and the Android SDK (the Gradle wrapper downloads the rest).

## Install (first time)

### 1. Prepare the watch

1. On the watch: **Settings → About watch →** tap **Build number** 7 times until developer mode is on.
2. **Settings → Developer options →** enable **ADB debugging**. For a cable-free install also enable
   **Wireless debugging** (and remember the IP:port and pairing code it shows).
3. Connect the watch to your computer:
   - **USB cradle:** put the watch on its charger and plug it into the computer; or
   - **Wireless:** on the watch open **Wireless debugging → Pair new device**, then run
     `adb pair <ip>:<pair-port>` and `adb connect <ip>:<debug-port>`.
4. `adb devices` should list the watch (e.g. `H631105000001E1M000799`).

### 2. Install the app

**Option A — one command from source** (builds a release APK and installs it with all permissions):

```sh
git clone https://github.com/Shreemanarjun/WiFiPortalGuard.git
cd WiFiPortalGuard
./install.sh <serial>        # serial is optional when one device is attached
```

**Option B — use the prebuilt APK from Releases**:

1. Download `app-release.apk` from the [latest release](https://github.com/Shreemanarjun/WiFiPortalGuard/releases/latest).
2. Install it and grant the permissions:

```sh
adb -s <serial> install -r app-release.apk
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.WRITE_SECURE_SETTINGS
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.NEARBY_WIFI_DEVICES
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.ACCESS_FINE_LOCATION
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.POST_NOTIFICATIONS
adb -s <serial> shell am start -n dev.shreeman.wifiportalguard/.MainActivity
```

**Option C — from the website**: open **[wifiportalguard.shreeman.dev](https://wifiportalguard.shreeman.dev)**,
tap **Download APK** (always the latest release) and follow the same install/grant commands as Option B.

The runtime permissions are also asked on first launch — tap Allow for each:

<table>
  <tr>
    <td><img src="docs/applist.png" width="170" alt="App list with WiFi Portal Guard icon" /><br /><sub>Open from the app list</sub></td>
    <td><img src="docs/perm_location.png" width="170" alt="Location permission" /><br /><sub>Allow location</sub></td>
    <td><img src="docs/perm_nearby.png" width="170" alt="Nearby devices permission" /><br /><sub>Allow nearby devices</sub></td>
    <td><img src="docs/perm_notifications.png" width="170" alt="Notification permission" /><br /><sub>Allow notifications</sub></td>
  </tr>
</table>

### 3. Connect to Wi-Fi

| Step | What to do | Screenshot |
| --- | --- | --- |
| 1 | Open **WiFi Portal Guard** from the app list. Without a connection the card shows **Not connected** and the scan list below. | <img src="docs/not_connected.png" width="150" alt="Not connected" /> |
| 2 | Tap your network in the list (scroll for more, or **+ Add hidden network** at the bottom). | <img src="docs/networks.png" width="150" alt="Network list" /> |
| 3 | Type the password (SHOW reveals it) and confirm with the keyboard's ✓ or **CONNECT**. | <img src="docs/connect_password.png" width="150" alt="Password entry" /> |
| 4 | The first time, Android asks **Allow suggested Wi-Fi networks?** — tap **ALLOW**. This is remembered for the app. | <img src="docs/allow_suggestions.png" width="150" alt="Allow suggested Wi-Fi networks" /> |
| 5 | Wear OS scans for networks on its own schedule; this can take up to ~2 minutes. Turning the screen off and on, or toggling Wi-Fi, forces an earlier scan. | <img src="docs/connecting.png" width="150" alt="Connecting" /> |
| 6 | When joined, the app verifies the internet: **Connected ✓ Internet OK** (or **Sign-in required** with **SIGN IN ON PHONE**). | <img src="docs/connected.png" width="150" alt="Connected and verified" /> |
| 7 | **DONE** returns to the main screen; the connected network is highlighted. | <img src="docs/main.png" width="150" alt="Main screen connected" /> |

### 4. Extras

<table>
  <tr>
    <td><img src="docs/saved.png" width="170" alt="Saved networks" /><br /><sub><b>SAVED</b> lists networks this app saved; <b>FORGET</b> removes one</sub></td>
    <td><img src="docs/hidden.png" width="170" alt="Hidden network" /><br /><sub><b>+ Add hidden network</b> for SSIDs that do not broadcast</sub></td>
  </tr>
</table>

A Wear OS tile with the current Wi-Fi state is included — add it from the watch's tile carousel.

## Notes

- **Portal sign-in:** captive-portal networks need a web sign-in (for example mobile number + OTP).
  Wear OS has no browser, so the app keeps the watch connected and detects the portal. **SIGN IN ON
  PHONE** opens the portal page in the paired phone's browser; finish there and tap **VERIFY**.
- **Scan timing:** after a suggestion is added, Wear OS joins it on its next connectivity scan
  (up to ~2 minutes when the watch has been disconnected for a while). The connect screen waits up
  to 3 minutes; leaving the screen is fine, the watch joins in the background.
- **Guard state:** `GUARD ✓` means `captive_portal_mode=0` is active. `GUARD OFF` appears when the
  ADB permission is missing — run the `pm grant ... WRITE_SECURE_SETTINGS` command and reopen the app.
- **Saved vs suggested networks:** networks saved by the phone's companion sync cannot be removed by
  this app; FORGET only removes suggestions this app created.

## Build

```sh
./gradlew :app:assembleRelease      # APK: app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug
```

The release build is signed with `release.keystore` when `keystore.properties` (storeFile,
storePassword, keyAlias, keyPassword) is present; otherwise it falls back to the debug key.
See `keystore.properties` fields in `app/build.gradle`.

## Tests, coverage & CI

```sh
./gradlew :app:testDebugUnitTest :app:jacocoTestReport :app:jacocoTestCoverageVerification
```

- Unit tests cover the pure logic: `WifiScanner` (security labels, RSSI levels, merging/sorting),
  `ConnectivityVerifier` (204 → OK, 3xx → portal with URL, failures, fallback, unreachable),
  `cleanSsid` and `TileState`.
- JaCoCo generates an HTML/XML report in `app/build/reports/jacoco/jacocoTestReport/` and the
  `jacocoTestCoverageVerification` task enforces a **90% line coverage minimum** per logic class
  (part of `check`).
- GitHub Actions (`.github/workflows/android.yml`) runs tests + coverage verification on every push
  and PR, builds the release APK and — for pushes of tags like `v1.1.0` — publishes a GitHub Release
  with the APK attached. For a release signed with the project key, add the repository secrets
  `RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Project layout

```
settings.gradle / build.gradle / gradle.properties   Gradle root (AGP 8.13, Kotlin 2.0)
app/build.gradle                                     App module, signing, JaCoCo, dependencies
app/src/main/AndroidManifest.xml
app/src/main/java/dev/shreeman/wifiportalguard/
  MainActivity.kt           status card, portal guard, network list, SAVED, hidden network footer
  ConnectActivity.kt        password entry, connect, wrong password detection, verify, sign in on phone
  SavedNetworksActivity.kt  saved suggestions with FORGET
  WifiScanner.kt            scan results -> deduplicated, sorted networks; security labels
  WifiConnector.kt          active SSID, suggestions (connect/forget/saved)
  ConnectivityVerifier.kt   HTTP probe: OK / portal / no internet
  Fixer.kt                  captive_portal_mode=0 + ContentObserver instant guard
  Scheduler.kt              hourly backup alarm + persisted JobScheduler job
  BootReceiver.kt           direct boot / boot / app update re-apply
  PeriodicJobService.kt     hourly backup + internet check + notification
  Notifier.kt               "Wi-Fi needs attention" notification
  PortalGuardTileService.kt Wear OS tile
  Integrations.kt           open portal on phone (RemoteActivityHelper) + tile refresh
  TileState.kt              tile state mapping
  SignalView.kt             signal bars icon
  PortalGuardApp.kt         Application: starts the guard observer
app/src/main/res/                                    layouts, drawables, strings, network security config
app/src/test/java/...                                JUnit tests for the pure logic
docs/                                                screenshots used in this README and the website
web/                                                 static landing page (index.html, style.css, assets/)
install.sh                                           one-command install: build, install, grant, launch
```

Website: the static page lives in `web/` and is deployed with Dokploy (Static build type, build path `web`,
container port 80, Let's Encrypt certificate) at https://wifiportalguard.shreeman.dev.

## License

MIT © 2026 Shreeman Arjun Sahu — see [LICENSE](LICENSE).
