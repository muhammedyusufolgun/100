#!/usr/bin/env bash
# Run on a disposable test emulator only; simulates charging and sets a test PIN.
set -Eeuo pipefail
set -x
trap 'echo "Failure at line $LINENO"; adb shell dumpsys activity activities | tail -90 || true; adb logcat -d -s ChargeMonitor:I AndroidRuntime:E || true' ERR
PKG=com.olgun.yuz
adb wait-for-device
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || { echo "Disposable emulator required"; exit 1; }
adb install -r 100.apk
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell cmd appops set --uid "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell cmd appops get "$PKG" SYSTEM_ALERT_WINDOW
adb shell dumpsys deviceidle whitelist +"$PKG"
adb shell svc power stayon false
adb shell dumpsys battery unplug
adb shell dumpsys battery set level 57
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
# First-run Android settings may briefly be launched even after adb grants.
# Bring the real launcher activity forward only after both one-time setup
# prompts have returned; otherwise an overview swipe removes Settings instead.
for i in 1 2 3 4; do
    adb shell am start -W -n "$PKG/.MainActivity"
    sleep 2
    ACT=$(adb shell dumpsys activity activities)
    if grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.MainActivity' <<< "$ACT"; then break; fi
    adb shell input keyevent KEYCODE_BACK
    sleep 1
done
ACT=$(adb shell dumpsys activity activities)
grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.MainActivity' <<< "$ACT"
adb shell dumpsys activity services "$PKG" | grep ChargeService
BEFORE=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test -n "$BEFORE"
adb logcat -c
# Dismiss the launcher task exactly like an upward overview swipe.
adb shell input keyevent KEYCODE_APP_SWITCH
sleep 2
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
adb shell input swipe "$((W/2))" "$((H*50/100))" "$((W/2))" "$((H*8/100))" 450
sleep 2
adb shell input keyevent KEYCODE_HOME
adb shell dumpsys activity services "$PKG" | grep ChargeService
AFTER=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test "$BEFORE" = "$AFTER"
# Log or recent task absence must prove the launcher task was removed.
LOG=$(adb logcat -d -s ChargeMonitor:I)
if ! grep -q 'Task removed; monitor remains active' <<< "$LOG"; then
  RECENTS=$(adb shell dumpsys activity recents)
  if grep -E 'Recent #[0-9]+:.*com.olgun.yuz' <<< "$RECENTS"; then
    echo "Launcher task still present"; exit 1
  fi
fi
echo "PASS: launcher removed while monitor PID remains $AFTER" 
# A cable connected while unlocked produces sound, not charge UI.
adb shell dumpsys battery set ac 1
sleep 3
adb logcat -d -s ChargeMonitor:I | grep 'Playing Bismillah'
if adb logcat -d -s ChargeMonitor:I | grep 'Locked charge display attached'; then exit 1; fi
adb shell dumpsys battery unplug
sleep 1
adb shell locksettings set-pin 5731
adb shell settings put secure lock_screen_lock_after_timeout 0
adb shell input keyevent KEYCODE_SLEEP
sleep 3
adb logcat -c
adb shell dumpsys battery set ac 1
sleep 4
adb logcat -d -s ChargeMonitor:I | grep 'Playing Bismillah'
adb logcat -d -s ChargeMonitor:I | grep 'Locked charge display attached'
adb shell dumpsys battery set level 100
sleep 4
adb logcat -d -s ChargeMonitor:I | grep 'Playing full-charge speech'
adb shell dumpsys battery unplug
sleep 2
adb shell dumpsys battery reset
echo "PASS: overview swipe, live monitor PID, unlocked speech only, locked display, full speech"
