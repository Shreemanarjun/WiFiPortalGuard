#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
PKG="dev.shreeman.wifiportalguard"
APK="$ROOT/app/build/outputs/apk/release/app-release.apk"

ADB=(adb)
SERIAL="${1:-${ANDROID_SERIAL:-}}"
if [ -n "$SERIAL" ]; then
  ADB+=( -s "$SERIAL" )
fi

if [ ! -f "$APK" ]; then
  (cd "$ROOT" && ./gradlew -q :app:assembleRelease)
fi

"${ADB[@]}" install -r "$APK"
"${ADB[@]}" shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS
"${ADB[@]}" shell pm grant "$PKG" android.permission.NEARBY_WIFI_DEVICES
"${ADB[@]}" shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
"${ADB[@]}" shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
"${ADB[@]}" shell am start -n "$PKG/.MainActivity" >/dev/null
echo "WiFi Portal Guard installed. Open it from the watch app list (or press the side button)."
