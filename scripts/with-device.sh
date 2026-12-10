#!/usr/bin/env bash
# Runs a command that uses the reference Pixel (connectedDebugAndroidTest, installDebug,
# adb commands of a manual check) while holding the device lock shared by every clone and
# project on this machine: ~/.cache/adb-locks/<serial>.lock (flock). A second caller waits
# for the first to finish instead of interrupting it. After taking the lock it runs
# scripts/check-device.sh and stops with its outcome if the device is not ready.
# The command gets ANDROID_SERIAL set to the locked device; its exit code is returned.
#   usage: scripts/with-device.sh ./gradlew connectedDebugAndroidTest
set -uo pipefail

(($# > 0)) || { echo "usage: $0 <command> [args...]" >&2; exit 64; }
command -v flock >/dev/null || { echo "error: flock not found" >&2; exit 1; }
command -v adb >/dev/null || { echo "error: adb not found" >&2; exit 1; }
here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

# The lock is per device: pick the serial the same way check-device.sh does.
if [[ -z "${ANDROID_SERIAL:-}" ]]; then
  serials=$(adb devices | awk 'NR > 1 && NF >= 2 { print $1 }')
  if [[ $(grep -c . <<<"$serials") -ne 1 ]]; then
    "$here/check-device.sh"
    exit $?
  fi
  export ANDROID_SERIAL=$serials
fi

lock_dir="$HOME/.cache/adb-locks"
mkdir -p "$lock_dir"
lock="$lock_dir/$ANDROID_SERIAL.lock"
exec 9>>"$lock"
if ! flock -n 9; then
  echo "device $ANDROID_SERIAL busy, waiting for the lock $lock held by: $(cat "$lock" 2>/dev/null)"
  flock 9
fi
printf '%s pid %s in %s: %s\n' "$(date '+%F %T')" "$$" "$PWD" "$*" >"$lock"
trap ': >"$lock"' EXIT
echo "device lock $lock taken"

"$here/check-device.sh" 9>&- || exit $?

# fd 9 is closed for the command, so a daemon it starts (Gradle) cannot keep the lock.
"$@" 9>&-
