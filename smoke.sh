#!/usr/bin/env bash
# Only run against the clean CI emulator. Never grant permissions on a personal device.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
pkg=app.nazar.media.trial
activity="$pkg/app.nazar.media.preview.Main"
adb install "$1"
check_launch() {
  adb shell am start -W -S -n "$activity"
  sleep 4
  adb shell dumpsys activity activities > /tmp/activities.txt
  if ! adb shell pidof "$pkg" || ! grep -i 'resumedactivity.*app.nazar.media.trial' /tmp/activities.txt; then
    adb logcat -b crash -d
    grep -i 'resumed' /tmp/activities.txt || true
    exit 1
  fi
  echo "Confirmed foreground activity: $1"
}
check_launch 'fresh install without permission'
adb shell pm grant "$pkg" android.permission.READ_MEDIA_IMAGES
adb shell pm grant "$pkg" android.permission.READ_MEDIA_VIDEO
check_launch 'relaunch with media permissions'
