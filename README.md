# WiFi Fix for Wear OS

A small standalone Wear OS app that makes captive-portal Wi-Fi networks (such as
Wifi Dabba) usable on a watch. It keeps the watch from blacklisting those
networks, lists nearby Wi-Fi networks, connects to one with a password, and
verifies the internet connection.

## Why

Wear OS ships with `captive_portal_mode=2` (AVOID). When a watch joins a network
that wants a browser sign-in (mobile number + OTP portals like Wifi Dabba), Wear
OS disconnects and permanently blacklists the saved network:

```
NetworkSelectionStatus NETWORK_SELECTION_PERMANENTLY_DISABLED
mNetworkSelectionDisableReason NETWORK_SELECTION_DISABLED_NO_INTERNET_PERMANENT
```

The network stays saved, but tapping it in Settings does nothing and auto-join
never retries it — so the watch "cannot connect" to it anymore.

## Features

- **Portal guard** — sets `captive_portal_mode=0` (and `network_avoid_bad_wifi=0`)
  so Wear OS stops avoiding captive-portal networks. Re-applied when the app
  opens, on boot, every 15 minutes (alarm + persisted JobScheduler job), and
  with one tap on **GUARD**.
- **Network list** — scans Wi-Fi and lists nearby networks with signal bars,
  security type and a lock icon. The connected network is highlighted.
- **Connect with password** — tap a network, enter the password (SHOW/HIDE), and
  the app hands a Wi-Fi network suggestion to the system. The first time, Android
  shows an "Allow suggested Wi-Fi networks?" dialog; tap **ALLOW**. After that
  the app's suggestions are approved and connections happen automatically.
  (Network suggestions are the only way a normal Android 10+ app is allowed to
  connect to a password-protected network.)
- **Verify** — after connecting, the app probes
  `connectivitycheck.gstatic.com/generate_204` itself and reports
  **Internet OK**, **Sign-in required** (captive portal detected, shows the
  portal URL) or **No internet**. Re-check any time with **VERIFY**.
- **Forget** — removes the app's suggestion for a network.
- **Standalone** — no phone or cloud required.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/main.png" width="200" alt="Main screen: connected, internet OK, portal guard on" /><br /><sub>Main screen</sub></td>
    <td align="center"><img src="docs/networks.png" width="200" alt="Scanned network list with signal bars and lock icons" /><br /><sub>Network list</sub></td>
    <td align="center"><img src="docs/connect.png" width="200" alt="Connect screen with password field" /><br /><sub>Connect</sub></td>
    <td align="center"><img src="docs/connected.png" width="200" alt="Connected and verified screen" /><br /><sub>Connected &amp; verified</sub></td>
  </tr>
</table>

## Requirements

- Wear OS 3+ (Android 11+). Tested on Wear OS 4 (Android 14), OPPO Watch.
- ADB access to the watch.
- `WRITE_SECURE_SETTINGS` is a protected system permission and must be granted
  once from a computer over ADB (the install script does it).
- Nearby Wi-Fi devices + Location runtime permissions (asked on first launch;
  needed to scan Wi-Fi and read the connected SSID). The install script grants
  them too.
- To build: JDK 17 and Android SDK (platform `android-35`, build-tools 35+).

## Install

### One command

```sh
./install.sh <serial>
```

`<serial>` is optional when only one device is attached (`adb devices` lists
it). The script builds the APK if needed, installs it, grants all required
permissions and opens the app on the watch.

### Manual

```sh
./build.sh
adb -s <serial> install -r WifiFix.apk
adb -s <serial> shell pm grant com.wififix.watch android.permission.WRITE_SECURE_SETTINGS
adb -s <serial> shell pm grant com.wififix.watch android.permission.NEARBY_WIFI_DEVICES
adb -s <serial> shell pm grant com.wififix.watch android.permission.ACCESS_FINE_LOCATION
adb -s <serial> shell am start -n com.wififix.watch/.MainActivity
```

`install.sh` accepts the serial as its first argument or via the
`ANDROID_SERIAL` environment variable.

### Use

1. Open **WiFi Fix** from the watch app list.
2. Tap a network, type the password and tap **CONNECT** (or the keyboard's ✓).
3. The first time, Android shows **Allow suggested Wi-Fi networks?** — tap
   **ALLOW**. This is remembered for the app.
4. The app waits for the watch to scan and join the network, then verifies the
   internet and shows **Connected ✓ Internet OK**.

### Notes

- After a suggestion is added, Wear OS joins it on its next connectivity scan.
  When the watch has been disconnected for a while that scan can be up to
  ~2 minutes away, so the connect screen waits up to 3 minutes. You can leave
  the screen; the watch still joins in the background and a **FORGET** /
  **VERIFY** is available from the network's screen.
- Captive-portal networks need a web sign-in (for example mobile number + OTP).
  Wear OS has no browser, so the app keeps the watch connected and reports
  **Sign-in required** with the portal URL when the network is still behind a
  sign-in page. Complete the sign-in the way you normally do, then tap
  **VERIFY**.
- **GUARD ✓** on the main card means the portal fix is active. Without the ADB
  permission it shows **GUARD OFF**.
- On dual-chip watches Wear OS may reset `captive_portal_mode` after deep sleep;
  the guard re-applies on boot and every 15 minutes.
- Networks saved by the watch's companion phone sync (the phone Wear OS app)
  cannot be removed by this app; **FORGET** only removes suggestions this app
  created. If a saved network is enabled and in range, Wear OS may prefer it
  over a suggestion.

## Build

`./build.sh` compiles resources and Java directly with `aapt2`, `javac`, `d8`,
`zipalign` and signs a debug APK (`WifiFix.apk`). Gradle is not required. Set
`ANDROID_HOME` if the Android SDK is not in the default location.

## Project layout

```
AndroidManifest.xml
build.sh                 build APK with SDK tools (no Gradle)
install.sh               install + grant permissions + launch
src/com/wififix/watch/
  MainActivity.java      status card, portal guard, network list
  ConnectActivity.java   password entry, connect, verify, forget
  WifiScanner.java       scan results -> deduplicated, sorted networks
  WifiConnector.java     active SSID + Wi-Fi network suggestions
  ConnectivityVerifier.java  HTTP probe: OK / portal / no internet
  Fixer.java             captive_portal_mode=0 logic
  Scheduler.java         15 min alarm + persisted periodic job
  BootReceiver.java      re-apply on boot / app update
  AlarmReceiver.java     periodic re-apply
  PeriodicJobService.java  periodic re-apply (JobScheduler backup)
  SignalView.java        signal bars icon
res/                     layouts, drawables, strings, colors
docs/                    app screenshots used in this README
```

## License

MIT © 2026 Shreeman Arjun Sahu — see [LICENSE](LICENSE).
