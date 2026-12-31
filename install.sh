#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
PKG="com.wififix.watch"
APK="$ROOT/WifiFix.apk"

ADB=(adb)
SERIAL="${1:-${ANDROID_SERIAL:-}}"
if [ -n "$SERIAL" ]; then
  ADB+=( -s "$SERIAL" )
fi

if [ ! -f "$APK" ]; then
  "$ROOT/build.sh"
fi

"${ADB[@]}" install -r "$APK"
"${ADB[@]}" shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS
"${ADB[@]}" shell pm grant "$PKG" android.permission.NEARBY_WIFI_DEVICES
"${ADB[@]}" shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
"${ADB[@]}" shell am start -n "$PKG/.MainActivity" >/dev/null
echo "WiFi Fix installed. Open it from the watch app list (or press the side button)."
