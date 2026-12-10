#!/usr/bin/env bash
# Checks that the reference Pixel is ready for instrumented tests and manual checks:
# connected and authorized over adb, stay_on_while_plugged_in = 7 (set if different),
# screen on and unlocked. Prints one outcome line and exits with its code:
#   0 ok · 2 not connected · 3 unauthorized · 4 locked (screen off or keyguard shown)
#   5 several devices and ANDROID_SERIAL not set · 1 adb missing or unexpected error
# The device is ANDROID_SERIAL if set, otherwise the only device listed by adb.
# It never unlocks the device: when locked, the user unlocks it by hand.
set -uo pipefail

command -v adb >/dev/null || { echo "error: adb not found" >&2; exit 1; }

devices=$(adb devices | awk 'NR > 1 && NF >= 2 { print $1 " " $2 }')
if [[ -n "${ANDROID_SERIAL:-}" ]]; then
  line=$(awk -v s="$ANDROID_SERIAL" '$1 == s' <<<"$devices")
else
  count=$(grep -c . <<<"$devices")
  if ((count > 1)); then
    echo "several devices: set ANDROID_SERIAL to one of: $(awk '{ printf "%s ", $1 }' <<<"$devices")"
    exit 5
  fi
  line=$devices
fi

serial=${line%% *}
state=${line#* }
if [[ -z "$line" ]]; then
  echo "not connected: no device${ANDROID_SERIAL:+ $ANDROID_SERIAL} in adb devices (connect the Pixel over USB with USB debugging on)"
  exit 2
fi
case "$state" in
  device) ;;
  unauthorized)
    echo "unauthorized: $serial (accept the adb key on the phone)"
    exit 3 ;;
  *)
    echo "not connected: $serial is $state"
    exit 2 ;;
esac

stay_on=$(adb -s "$serial" shell settings get global stay_on_while_plugged_in | tr -d '\r')
if [[ "$stay_on" != 7 ]]; then
  adb -s "$serial" shell settings put global stay_on_while_plugged_in 7 \
    || { echo "error: cannot set stay_on_while_plugged_in on $serial" >&2; exit 1; }
  echo "stay_on_while_plugged_in on $serial was ${stay_on:-unset}, now 7"
fi

wakefulness=$(adb -s "$serial" shell dumpsys power | tr -d '\r' \
  | sed -n 's/^ *mWakefulness=\([A-Za-z]*\)$/\1/p' | head -1)
keyguard=$(adb -s "$serial" shell dumpsys window | tr -d '\r' \
  | sed -n 's/^ *isKeyguardShowing=\([a-z]*\)$/\1/p' | head -1)
if [[ -z "$wakefulness" || -z "$keyguard" ]]; then
  echo "error: cannot read screen state of $serial (mWakefulness='$wakefulness', isKeyguardShowing='$keyguard')" >&2
  exit 1
fi
if [[ "$wakefulness" != Awake ]]; then
  echo "locked: $serial screen is off ($wakefulness): turn it on and unlock it"
  exit 4
fi
if [[ "$keyguard" != false ]]; then
  echo "locked: $serial shows the lock screen: unlock it"
  exit 4
fi
echo "ok: $serial connected, screen on and unlocked, stay_on_while_plugged_in = 7"
