<div align="center">

# 📶 WiFi Portal Guard

**Captive‑portal Wi‑Fi that works on your Wear OS watch** — portal guard · network list · password connect · internet verify · sign in from your phone

[![Android CI](https://github.com/Shreemanarjun/WiFiPortalGuard/actions/workflows/android.yml/badge.svg)](https://github.com/Shreemanarjun/WiFiPortalGuard/actions/workflows/android.yml)
[![Website](https://img.shields.io/badge/website-wifiportalguard.shreeman.dev-7ce0a3?logo=googlechrome&logoColor=white)](https://wifiportalguard.shreeman.dev)
[![Download APK](https://img.shields.io/badge/download-app--release.apk-2ea44f?logo=android&logoColor=white)](https://github.com/Shreemanarjun/WiFiPortalGuard/releases/latest/download/app-release.apk)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Platform](https://img.shields.io/badge/Wear%20OS-3%2B%20%C2%B7%20Android%2011%2B-4285F4)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
[![Release](https://img.shields.io/github/v/release/Shreemanarjun/WiFiPortalGuard?color=blue&logo=github)](https://github.com/Shreemanarjun/WiFiPortalGuard/releases)

<a href="https://wifiportalguard.shreeman.dev"><img src="docs/main.png" width="170" alt="Main screen: connected and verified" /></a>
<a href="https://wifiportalguard.shreeman.dev"><img src="docs/networks.png" width="170" alt="Network list" /></a>
<a href="https://wifiportalguard.shreeman.dev"><img src="docs/connect.png" width="170" alt="Connect with password" /></a>
<a href="https://wifiportalguard.shreeman.dev"><img src="docs/connected.png" width="170" alt="Connected and verified" /></a>

🌐 **[wifiportalguard.shreeman.dev](https://wifiportalguard.shreeman.dev)** — download the APK, screenshots and the illustrated first‑time guide on one page.

[Why](#why) · [Features](#features) · [Install](#install-first-time) · [Notes](#notes) · [Build](#build) · [Tests and CI](#tests-coverage-and-ci) · [Layout](#project-layout) · [License](#license)

</div>

---

## Why

Wear OS ships with `captive_portal_mode=2` (AVOID). When a watch joins a network that wants a
browser sign‑in (mobile number + OTP portals like **Wifi Dabba**), Wear OS disconnects and
permanently blacklists the saved network:

```text
NetworkSelectionStatus     NETWORK_SELECTION_PERMANENTLY_DISABLED
mNetworkSelectionDisableReason  NETWORK_SELECTION_DISABLED_NO_INTERNET_PERMANENT
```

The network stays saved, but tapping it in Settings does nothing and auto‑join never retries it.
**WiFi Portal Guard** sets `captive_portal_mode=0` and `network_avoid_bad_wifi=0` and keeps it that way.

## Features

| | Feature | What it does |
| :-: | --- | --- |
| 🛡 | **Portal guard** | Applies the fix on launch, on direct boot, hourly as a backup, and **instantly** whenever anything touches the portal settings (`ContentObserver`). `GUARD ✓` on the main card shows it is active. |
| 📶 | **Network list** | Scans Wi‑Fi and lists nearby networks with signal bars, security type and a lock icon; the connected network is highlighted. |
| 🔑 | **Connect with password** | Tap a network, enter the password (SHOW/HIDE); the app hands a Wi‑Fi network suggestion to the system. Android asks once to allow WiFi Portal Guard — after that connections happen automatically. Supports Open, WPA2, WPA3, WPA2/WPA3 and OWE. |
| 🙈 | **Hidden networks** | **+ Add hidden network** at the end of the list — type the SSID and password. |
| ✅ | **Verify** | Probes `connectivitycheck.gstatic.com/generate_204` itself and reports **Internet OK**, **Sign‑in required** (portal detected) or **No internet**. Re‑check any time with VERIFY. |
| 📱 | **Sign in on phone** | When a portal is detected, **SIGN IN ON PHONE** opens the sign‑in page in the paired phone's browser; finish there and tap VERIFY. |
| ⚡ | **Wrong password feedback** | Authentication failures are caught from the supplicant state and reported as “Wrong password” instead of waiting for the timeout. |
| 💾 | **Saved networks** | The **SAVED** screen lists the networks this app saved; **FORGET** removes one. |
| 🔔 | **Notifications** | A notification appears when the connected network needs portal sign‑in or has no internet (hourly background check + every verify). |
| ⌚ | **Wear OS tile** | Shows the connection and internet state at a glance; tapping opens the app. |
| 🧍 | **Standalone** | No phone app or cloud required. |

## Install (first time)

> **Requirements**
> - Wear OS 3+ (Android 11+). Tested on Wear OS 4 (Android 14), OPPO Watch.
> - ADB access to the watch (USB charging cradle or wireless debugging).
> - A computer with `adb` (Android platform‑tools).
> - `WRITE_SECURE_SETTINGS` is a protected permission granted once over ADB. Without it the app
>   still scans and connects — the GUARD chip simply shows `GUARD OFF` until the grant command is run.
> - Building from source needs JDK 17 and the Android SDK (the Gradle wrapper downloads the rest).

### 1 · Prepare the watch

1. **Settings → About watch →** tap **Build number** 7 times until developer mode is on.
2. **Settings → Developer options →** enable **ADB debugging**. For a cable‑free install also enable
   **Wireless debugging** (remember the IP:port and pairing code it shows).
3. Connect the watch to your computer:
   - **USB cradle:** put the watch on its charger and plug it into the computer; or
   - **Wireless:** on the watch open **Wireless debugging → Pair new device**, then run
     `adb pair <ip>:<pair-port>` and `adb connect <ip>:<debug-port>`.
4. `adb devices` should list the watch (e.g. `H631105000001E1M000799`).

### 2 · Install the app

**Option A — one command from source** (builds a release APK and installs it with all permissions):

```sh
git clone https://github.com/Shreemanarjun/WiFiPortalGuard.git
cd WiFiPortalGuard
./install.sh <serial>        # serial is optional when one device is attached
```

**Option B — prebuilt APK from [Releases](https://github.com/Shreemanarjun/WiFiPortalGuard/releases/latest):**

```sh
adb -s <serial> install -r app-release.apk
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.WRITE_SECURE_SETTINGS
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.NEARBY_WIFI_DEVICES
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.ACCESS_FINE_LOCATION
adb -s <serial> shell pm grant dev.shreeman.wifiportalguard android.permission.POST_NOTIFICATIONS
adb -s <serial> shell am start -n dev.shreeman.wifiportalguard/.MainActivity
```

**Option C — from the website:** open **[wifiportalguard.shreeman.dev](https://wifiportalguard.shreeman.dev)**,
tap **Download APK** (always the latest release) and use the same grant commands as Option B.

The runtime permissions are also asked on first launch — tap **Allow** for each:

<table align="center">
  <tr>
    <td align="center"><img src="docs/applist.png" width="165" alt="App list with WiFi Portal Guard icon" /><br /><sub><b>Open from the app list</b></sub></td>
    <td align="center"><img src="docs/perm_location.png" width="165" alt="Location permission" /><br /><sub><b>Allow location</b></sub></td>
    <td align="center"><img src="docs/perm_nearby.png" width="165" alt="Nearby devices permission" /><br /><sub><b>Allow nearby devices</b></sub></td>
    <td align="center"><img src="docs/perm_notifications.png" width="165" alt="Notification permission" /><br /><sub><b>Allow notifications</b></sub></td>
  </tr>
</table>

### 3 · Connect to Wi‑Fi

| Step | What to do | Screenshot |
| :-: | --- | :-: |
| **1** | Open **WiFi Portal Guard**. Without a connection the card shows **Not connected** and the scan list below. | <img src="docs/not_connected.png" width="140" alt="Not connected" /> |
| **2** | Tap your network in the list (scroll for more, or **+ Add hidden network** at the bottom). | <img src="docs/networks.png" width="140" alt="Network list" /> |
| **3** | Type the password (SHOW reveals it) and confirm with the keyboard's ✓ or **CONNECT**. | <img src="docs/connect_password.png" width="140" alt="Password entry" /> |
| **4** | First time only: Android asks **Allow suggested Wi‑Fi networks?** — tap **ALLOW**. | <img src="docs/allow_suggestions.png" width="140" alt="Allow suggested Wi-Fi networks" /> |
| **5** | Wear OS scans on its own schedule (up to ~2 min). Turning the screen off/on or toggling Wi‑Fi forces an earlier scan. | <img src="docs/connecting.png" width="140" alt="Connecting" /> |
| **6** | When joined, the app verifies the internet: **Connected ✓ Internet OK** (or **Sign‑in required** with **SIGN IN ON PHONE**). | <img src="docs/connected.png" width="140" alt="Connected and verified" /> |
| **7** | **DONE** returns to the main screen; the connected network is highlighted. | <img src="docs/main.png" width="140" alt="Main screen connected" /> |

### 4 · Extras

<table align="center">
  <tr>
    <td align="center"><img src="docs/saved.png" width="165" alt="Saved networks" /><br /><sub><b>SAVED</b> lists networks this app saved; <b>FORGET</b> removes one</sub></td>
    <td align="center"><img src="docs/hidden.png" width="165" alt="Hidden network" /><br /><sub><b>+ Add hidden network</b> for SSIDs that do not broadcast</sub></td>
  </tr>
</table>

A Wear OS **tile** with the current Wi‑Fi state is included — add it from the watch's tile carousel.

## Notes

| Topic | Details |
| --- | --- |
| **Portal sign‑in** | Captive‑portal networks need a web sign‑in (e.g. mobile number + OTP). Wear OS has no browser, so the app keeps the watch connected and detects the portal. **SIGN IN ON PHONE** opens the portal page in the paired phone's browser; finish there and tap **VERIFY**. |
| **Scan timing** | After a suggestion is added, Wear OS joins on its next connectivity scan (up to ~2 min when disconnected for a while). The connect screen waits up to 3 min; leaving is fine — the watch joins in the background. |
| **Guard state** | `GUARD ✓` means `captive_portal_mode=0` is active. `GUARD OFF` appears when the ADB permission is missing — run the `pm grant … WRITE_SECURE_SETTINGS` command and reopen the app. |
| **Saved vs suggested** | Networks saved by the phone's companion sync cannot be removed by this app; **FORGET** only removes suggestions this app created. |

## Build

```sh
./gradlew :app:assembleRelease      # → app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
```

The release build is signed with `release.keystore` when `keystore.properties` (`storeFile`,
`storePassword`, `keyAlias`, `keyPassword`) is present; otherwise it falls back to the debug key.
The keystore and `keystore.properties` are git‑ignored — never commit them.

## Tests, coverage and CI

| Gate | Command | What it checks |
| --- | --- | --- |
| **Unit tests** | `./gradlew :app:testDebugUnitTest` | Pure logic: `WifiScanner` (security labels, RSSI levels, merge/sort), `ConnectivityVerifier` (204 → OK, 3xx → portal URL, failures, fallback, unreachable), `cleanSsid`, `TileState`. |
| **Coverage** | `./gradlew :app:jacocoTestReport :app:jacocoTestCoverageVerification` | JaCoCo report in `app/build/reports/jacoco/jacocoTestReport/`; enforces a **90 % line minimum** per logic class (part of `check`). |
| **Release** | `./gradlew :app:assembleRelease` | Release APK; signed with the release key when `keystore.properties` or CI secrets are present. |
| **CI** | [`.github/workflows/android.yml`](.github/workflows/android.yml) | Runs only for release tags (`v*`): tests + coverage gate, coverage artifact, release APK artifact, and publishes a GitHub Release with `app-release.apk`. |

Release signing secrets: `RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Project layout

```text
WiFiPortalGuard/
├── app/
│   ├── build.gradle                      # app module: signing, JaCoCo, tests, dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/dev/shreeman/wifiportalguard/
│       │   │   ├── PortalGuardApp.kt     # Application: starts the guard observer
│       │   │   ├── MainActivity.kt       # status card, guard, network list, SAVED, hidden networks
│       │   │   ├── ConnectActivity.kt    # password, connect, wrong password, verify, sign in on phone
│       │   │   ├── SavedNetworksActivity.kt
│       │   │   ├── WifiScanner.kt        # scan results → deduplicated, sorted networks
│       │   │   ├── WifiConnector.kt      # active SSID, suggestions (connect/forget/saved)
│       │   │   ├── ConnectivityVerifier.kt  # HTTP probe: OK / portal / no internet
│       │   │   ├── Fixer.kt              # captive_portal_mode=0 + ContentObserver instant guard
│       │   │   ├── Scheduler.kt          # hourly backup alarm + persisted job
│       │   │   ├── BootReceiver.kt / AlarmReceiver.kt / PeriodicJobService.kt
│       │   │   ├── Notifier.kt           # "Wi-Fi needs attention" notification
│       │   │   ├── PortalGuardTileService.kt / TileState.kt / Integrations.kt
│       │   │   └── SignalView.kt         # signal bars icon
│       │   └── res/                      # layouts, drawables, strings, network security config
│       └── test/java/dev/shreeman/wifiportalguard/   # JUnit tests for the pure logic
├── docs/                                 # screenshots used in this README and the website
├── web/                                  # static landing page → https://wifiportalguard.shreeman.dev
├── .github/workflows/android.yml         # CI + release pipeline
├── build.gradle · settings.gradle · gradle.properties · gradlew
├── install.sh                            # one command: build, install, grant, launch
└── LICENSE
```

The website is the static page in `web/`, deployed with Dokploy (Static build type, build path `web`,
container port 80, Let's Encrypt) at **https://wifiportalguard.shreeman.dev**.

## License

[MIT](LICENSE) © 2026 [Shreeman Arjun Sahu](https://shreeman.dev)

<div align="center">

**[Website](https://wifiportalguard.shreeman.dev)** · **[GitHub](https://github.com/Shreemanarjun/WiFiPortalGuard)** · **[Releases](https://github.com/Shreemanarjun/WiFiPortalGuard/releases)** · **[Report an issue](https://github.com/Shreemanarjun/WiFiPortalGuard/issues)**

<sub>Made for watches that just want to stay online 📶</sub>

</div>
