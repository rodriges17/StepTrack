#!/usr/bin/env bash
set -euo pipefail
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
apk="${1:?APK fehlt}"
certificate() {
  "$tools/apksigner" verify --print-certs "$1" | awk '/certificate SHA-256 digest:/ {print $NF}'
}
current=$(certificate "$apk")
test -n "$current"
if [[ -n "${2:-}" ]]; then
  test "$current" = "$(certificate "$2")"
fi
info=$("$tools/aapt" dump badging "$apk")
grep -F "package: name='ch.rodriges17.steptrack' versionCode='1' versionName='0.1.0'" <<<"$info"
grep -F "sdkVersion:'34'" <<<"$info"
permissions=$("$tools/aapt" dump permissions "$apk")
grep -F "android.permission.health.READ_STEPS" <<<"$permissions"
if grep -E 'android.permission.(INTERNET|health.WRITE_)' <<<"$permissions"; then
  exit 1
fi
manifest=$("$tools/aapt" dump xmltree "$apk" AndroidManifest.xml)
grep -E 'android:allowBackup.*0x0$' <<<"$manifest"
